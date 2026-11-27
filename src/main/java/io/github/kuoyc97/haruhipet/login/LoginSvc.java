package io.github.kuoyc97.haruhipet.login;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.jwt.AuthCookie;
import io.github.kuoyc97.haruhipet.jwt.JwtParams;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginSvc {
    /** 登入時間以店家所在時區記錄，不受主機時區影響（容器預設 UTC）。 */
    static final DateTimeFormatter LOGIN_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Taipei");

    private final LoginRepository repository;
    private final JwtSvc jwtsvc;
    private final PasswordEncoder passwordEncoder;

    /** 帳號不存在時用來比對的假雜湊，讓回應時間與密碼錯誤一致。 */
    private final String dummyHash;

    @Value("${app.cookie.secure}")
    private boolean cookieSecure;

    public LoginSvc(LoginRepository repository, JwtSvc jwtsvc, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.jwtsvc = jwtsvc;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public ResponseEntity<Map<String, Object>> login(LoginDto dto) {
        LoginEntity entity = repository.findByAccount(dto.account);

        Map<String, Object> loginStatus = new HashMap<>();

        // 帳號不存在也要跑一次比對：不區分帳號不存在或密碼錯誤，訊息與耗時都相同，避免可藉此探測帳號
        boolean matched =
                passwordEncoder.matches(dto.password, entity != null ? entity.pwd : dummyHash);
        if (entity == null || !matched) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "帳號或密碼錯誤");
        }

        // 密碼正確才提示已停用，不知道密碼的人無法藉此探測哪些帳號存在或被停用
        if (entity.status != ActiveStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "此帳號已停用，請聯絡系統管理員");
        }

        JwtParams params = new JwtParams();
        params.adminName = entity.name;
        params.loginDate = LocalDateTime.now(SHOP_ZONE).format(LOGIN_DATE_FORMAT);
        params.account = entity.account;
        params.pk = entity.pk;
        params.pwdFp = PasswordFingerprint.of(entity.pwd);

        String token = jwtsvc.generateJwt(params);

        ResponseCookie cookie = AuthCookie.issued(token, cookieSecure);

        Map<String, String> adminInfo = new HashMap<>();
        adminInfo.put("name", params.adminName);
        adminInfo.put("loginDate", params.loginDate);
        adminInfo.put("account", params.account);
        adminInfo.put("pk", params.pk);

        loginStatus.put("data", adminInfo);

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(loginStatus);
    }

    public ResponseEntity<?> getLoginInfo() {
        // 未登入由 Spring Security 回 401（token 無效則由 JwtFilter），到得了這裡就是已登入，所以只回身分資料，前端以 HTTP 狀態碼判斷登入
        Map<String, Object> infoStatus = new HashMap<>();
        Map<String, String> adminInfo = new HashMap<>();

        adminInfo.put("name", AdminInfo.get().getName());
        adminInfo.put("loginDate", AdminInfo.get().getLoginDate());
        adminInfo.put("account", AdminInfo.get().getAccount());
        // pk 不隨帳號改名而變，前端以此判斷「是不是在編輯自己」
        adminInfo.put("pk", AdminInfo.get().getPk());

        infoStatus.put("data", adminInfo);
        return ResponseEntity.ok(infoStatus);
    }

    public ResponseEntity<Void> logout() {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, AuthCookie.expired(cookieSecure).toString())
                .build();
    }
}
