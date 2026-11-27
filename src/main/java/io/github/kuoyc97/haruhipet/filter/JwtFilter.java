package io.github.kuoyc97.haruhipet.filter;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.jwt.AuthCookie;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.login.LoginEntity;
import io.github.kuoyc97.haruhipet.login.LoginRepository;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 驗證 cookie 裡的 JWT，通過時把登入者寫入 AdminInfo（即 SecurityContext）。 沒帶 cookie 時不處理，交由 Security 的授權規則判定未登入並回
 * 401。
 */
public class JwtFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtFilter.class);

    private final JwtSvc jwt;
    private final LoginRepository loginRepository;
    private final boolean cookieSecure;
    private final RequestMatcher publicEndpoints;
    private final AuthenticationEntryPoint entryPoint;

    public JwtFilter(
            JwtSvc jwt,
            LoginRepository loginRepository,
            boolean cookieSecure,
            RequestMatcher publicEndpoints,
            AuthenticationEntryPoint entryPoint) {
        this.jwt = jwt;
        this.loginRepository = loginRepository;
        this.cookieSecure = cookieSecure;
        this.publicEndpoints = publicEndpoints;
        this.entryPoint = entryPoint;
    }

    /** 不需登入的端點完全不看 token：帶著失效 cookie 也能登入、登出。 */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicEndpoints.matches(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        String token = null;

        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookie.getName().equals(AuthCookie.NAME)) {
                    token = cookie.getValue();
                    break;
                }
            }
        }

        if (token == null) {
            chain.doFilter(request, response);
            return;
        }

        // try/catch 只包 token 驗證：只擋「token 過期或偽造」這類驗證失敗，
        // 不能把 chain.doFilter() 也包進來——包進來的話，Controller/Svc/資料庫層丟出的任何例外
        // 都會被這裡誤判成「未登入」而回 401，蓋掉真正的錯誤原因（例如應該回 500 的情況）。
        Claims claims;
        try {
            claims = jwt.parseToken(token);
        } catch (Exception e) {
            log.debug("token 無效或已過期：{}", e.getClass().getSimpleName());
            rejectToken(request, response);
            return;
        }

        // 缺任一欄位的 token 視為無效（adminpk、pwdfp 是改版後才有，舊 token 缺少，重新登入即可）
        String name = claimAsString(claims, JwtSvc.CLAIM_ADMIN_NAME);
        String loginDate = claimAsString(claims, JwtSvc.CLAIM_LOGIN_DATE);
        String account = claimAsString(claims, JwtSvc.CLAIM_ACCOUNT);
        String pk = claimAsString(claims, JwtSvc.CLAIM_ADMIN_PK);
        String pwdFingerprint = claimAsString(claims, JwtSvc.CLAIM_PWD_FINGERPRINT);
        if (name == null
                || loginDate == null
                || account == null
                || pk == null
                || pwdFingerprint == null) {
            List<String> missing = new ArrayList<>();
            if (name == null) {
                missing.add(JwtSvc.CLAIM_ADMIN_NAME);
            }
            if (loginDate == null) {
                missing.add(JwtSvc.CLAIM_LOGIN_DATE);
            }
            if (account == null) {
                missing.add(JwtSvc.CLAIM_ACCOUNT);
            }
            if (pk == null) {
                missing.add(JwtSvc.CLAIM_ADMIN_PK);
            }
            if (pwdFingerprint == null) {
                missing.add(JwtSvc.CLAIM_PWD_FINGERPRINT);
            }
            log.warn("token 缺少欄位 {}，視為無效", missing);
            rejectToken(request, response);
            return;
        }
        AdminInfoDto dto = new AdminInfoDto();
        dto.setName(name);
        dto.setLoginDate(loginDate);
        dto.setAccount(account);
        dto.setPk(pk);

        // 帳號已被刪除，或密碼在登入後被改過（密碼指紋對不上），這張 token 就不再有效。
        // 查資料庫放在 try 之外：資料庫故障要讓例外往上拋成 500，不能被誤判成「未登入」。
        LoginEntity admin = loginRepository.findById(dto.getPk()).orElse(null);
        if (admin == null) {
            log.info("token 失效：管理員 {} 已不存在", dto.getPk());
            rejectToken(request, response);
            return;
        }
        if (!PasswordFingerprint.of(admin.pwd).equals(pwdFingerprint)) {
            log.info("token 失效：管理員 {} 的密碼在登入後被改過", dto.getPk());
            rejectToken(request, response);
            return;
        }
        if (admin.status != ActiveStatus.ACTIVE) {
            log.info("token 失效：管理員 {} 已停用", dto.getPk());
            rejectToken(request, response);
            return;
        }
        AdminInfo.set(dto);

        try {
            chain.doFilter(request, response);
        } finally {
            AdminInfo.remove();
        }
    }

    /** 取出 claim 的文字內容；沒有這個欄位回 null。 */
    private static String claimAsString(Claims claims, String key) {
        Object value = claims.get(key);
        return value == null ? null : value.toString();
    }

    /** 請求帶了 token 但不被接受：回 401，並順便清掉瀏覽器上這張失效的 cookie， 否則它會一直被帶上來，每個請求都白跑一次驗證。 */
    private void rejectToken(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        response.addHeader(HttpHeaders.SET_COOKIE, AuthCookie.expired(cookieSecure).toString());
        entryPoint.commence(request, response, new BadCredentialsException("token 不被接受"));
    }
}
