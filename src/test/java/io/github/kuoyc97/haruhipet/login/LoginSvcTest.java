package io.github.kuoyc97.haruhipet.login;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.jwt.AuthCookie;
import io.github.kuoyc97.haruhipet.jwt.JwtParams;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

/** 登入失敗回 401 Problem Details（由 ApiExceptionHandler 轉換），不區分帳號不存在或密碼錯誤。 */
class LoginSvcTest {

    private final LoginRepository repository = mock(LoginRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtSvc jwtSvc = mock(JwtSvc.class);
    private LoginSvc svc;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");
        svc = new LoginSvc(repository, jwtSvc, passwordEncoder);
    }

    private LoginDto dto(String account, String password) {
        LoginDto dto = new LoginDto();
        dto.account = account;
        dto.password = password;
        return dto;
    }

    private void assertUnauthorized(LoginDto dto) {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.login(dto));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("帳號或密碼錯誤", ex.getReason());
    }

    @Test
    void 帳號不存在回401() {
        assertUnauthorized(dto("nobody", "pw"));
    }

    @Test
    void 帳號不存在仍與假雜湊比對一次_耗時與密碼錯誤一致() {
        assertUnauthorized(dto("nobody", "pw"));
        verify(passwordEncoder).matches("pw", "dummy-hash");
    }

    @Test
    void 密碼錯誤回401_訊息與帳號不存在相同() {
        LoginEntity entity = new LoginEntity();
        entity.pwd = "hash";
        when(repository.findByAccount("admin")).thenReturn(entity);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        assertUnauthorized(dto("admin", "wrong"));
    }

    @Test
    void 帳號密碼為必填() {
        Map<String, String> result = violations(dto(" ", null));
        assertEquals("帳號為必填", result.get("account"));
        assertEquals("密碼為必填", result.get("password"));
    }

    @Test
    void 登入成功時token帶pk與密碼指紋() {
        LoginEntity entity = new LoginEntity();
        entity.pk = "ad1";
        entity.account = "boss";
        entity.name = "店長";
        entity.pwd = "$2a$10$storedhash";
        entity.status = ActiveStatus.ACTIVE;
        when(repository.findByAccount("boss")).thenReturn(entity);
        when(passwordEncoder.matches("pw", "$2a$10$storedhash")).thenReturn(true);
        when(jwtSvc.generateJwt(org.mockito.ArgumentMatchers.any(JwtParams.class)))
                .thenReturn("token");

        svc.login(dto("boss", "pw"));

        ArgumentCaptor<JwtParams> captor = ArgumentCaptor.forClass(JwtParams.class);
        verify(jwtSvc).generateJwt(captor.capture());
        assertEquals("ad1", captor.getValue().pk);
        assertEquals(PasswordFingerprint.of("$2a$10$storedhash"), captor.getValue().pwdFp);
        assertNotEquals("$2a$10$storedhash", captor.getValue().pwdFp);
    }

    @Test
    void 帳號已停用且密碼正確_回403並提示已停用() {
        LoginEntity entity = new LoginEntity();
        entity.pwd = "hash";
        entity.status = ActiveStatus.INACTIVE;
        when(repository.findByAccount("off")).thenReturn(entity);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.login(dto("off", "pw")));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("此帳號已停用，請聯絡系統管理員", ex.getReason());
        verify(jwtSvc, never()).generateJwt(any());
    }

    @Test
    void 帳號已停用但密碼錯誤_仍是一般的401_不洩漏停用狀態() {
        LoginEntity entity = new LoginEntity();
        entity.pwd = "hash";
        entity.status = ActiveStatus.INACTIVE;
        when(repository.findByAccount("off")).thenReturn(entity);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertUnauthorized(dto("off", "wrong"));
    }

    @Test
    void 取得登入資訊只回身分資料_不帶status與message() {
        AdminInfoDto info = new AdminInfoDto();
        info.setName("店長");
        info.setLoginDate("today");
        info.setAccount("boss");
        info.setPk("ad1");
        AdminInfo.set(info);
        try {
            Map<?, ?> body = (Map<?, ?>) svc.getLoginInfo().getBody();

            assertEquals(java.util.Set.of("data"), body.keySet());
            assertEquals(
                    Map.of("name", "店長", "loginDate", "today", "account", "boss", "pk", "ad1"),
                    body.get("data"));
        } finally {
            AdminInfo.remove();
        }
    }

    @Test
    void 登入成功只回身分資料_不帶status與message() {
        LoginEntity entity = new LoginEntity();
        entity.pk = "ad1";
        entity.account = "boss";
        entity.name = "店長";
        entity.pwd = "hash";
        entity.status = ActiveStatus.ACTIVE;
        when(repository.findByAccount("boss")).thenReturn(entity);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
        when(jwtSvc.generateJwt(any(JwtParams.class))).thenReturn("token");

        Map<?, ?> body = svc.login(dto("boss", "pw")).getBody();

        assertEquals(java.util.Set.of("data"), body.keySet());
        Map<?, ?> data = (Map<?, ?>) body.get("data");
        assertEquals("店長", data.get("name"));
        assertEquals("boss", data.get("account"));
        assertEquals("ad1", data.get("pk"));
    }

    @Test
    void 登入時間為台灣時間_格式為年月日時分秒() {
        LoginEntity entity = new LoginEntity();
        entity.pwd = "hash";
        entity.status = ActiveStatus.ACTIVE;
        when(repository.findByAccount("boss")).thenReturn(entity);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
        when(jwtSvc.generateJwt(any(JwtParams.class))).thenReturn("token");

        Map<?, ?> data = (Map<?, ?>) svc.login(dto("boss", "pw")).getBody().get("data");

        LocalDateTime loginDate =
                LocalDateTime.parse((String) data.get("loginDate"), LoginSvc.LOGIN_DATE_FORMAT);
        LocalDateTime taipeiNow = LocalDateTime.now(ZoneId.of("Asia/Taipei"));
        assertTrue(Duration.between(loginDate, taipeiNow).abs().toMinutes() < 1);
    }

    @Test
    void 登出回200_無body_並以SetCookie清除cookie() {
        ResponseEntity<Void> res = svc.logout();

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNull(res.getBody());
        assertEquals(
                AuthCookie.expired(false).toString(),
                res.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
    }
}
