package io.github.kuoyc97.haruhipet.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.login.LoginEntity;
import io.github.kuoyc97.haruhipet.login.LoginRepository;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import io.github.kuoyc97.haruhipet.web.SecurityConfig;
import io.jsonwebtoken.Claims;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 單獨測 JwtFilter 的 token 驗證。未帶 token 的 401、白名單、CORS 等經過整條 Security filter chain 的行為見
 * LoginControllerTest。
 */
class JwtFilterTest {

    private static final String EXPECTED_BODY =
            "{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"登入已逾期，請重新登入\",\"instance\":\"/pet/list\"}";

    private final JwtSvc jwtSvc = mock(JwtSvc.class);
    private final LoginRepository loginRepository = mock(LoginRepository.class);
    private final JwtFilter filter =
            new JwtFilter(
                    jwtSvc,
                    loginRepository,
                    false,
                    SecurityConfig.PUBLIC_ENDPOINTS,
                    SecurityConfig.unauthorizedEntryPoint());

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse doFilter(MockHttpServletRequest request, MockFilterChain chain)
            throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCharacterEncoding("UTF-8");
        filter.doFilter(request, response, chain);
        return response;
    }

    private void assertExpiredCookieSent(MockHttpServletResponse response) {
        String setCookie = response.getHeader("Set-Cookie");
        assertTrue(
                setCookie != null
                        && setCookie.startsWith("haru-token=")
                        && setCookie.contains("Max-Age=0"),
                "應清除失效的 cookie，實際為：" + setCookie);
    }

    @Test
    void 未帶token不設登入資訊_交給後續授權判定且不清cookie() throws Exception {
        AtomicReference<Authentication> seen = new AtomicReference<>();
        MockFilterChain chain =
                new MockFilterChain() {
                    @Override
                    public void doFilter(ServletRequest req, ServletResponse res) {
                        seen.set(SecurityContextHolder.getContext().getAuthentication());
                    }
                };
        MockHttpServletResponse response =
                doFilter(new MockHttpServletRequest("GET", "/pet/list"), chain);

        assertEquals(200, response.getStatus());
        assertNull(seen.get());
        assertNull(response.getHeader("Set-Cookie"));
    }

    @Test
    void token無效回401ProblemDetails且不進入後續流程() throws Exception {
        when(jwtSvc.parseToken("bad")).thenThrow(new IllegalArgumentException("invalid"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/pet/list");
        request.setCookies(new Cookie("haru-token", "bad"));
        MockFilterChain chain = new MockFilterChain();

        MockHttpServletResponse response = doFilter(request, chain);

        assertEquals(401, response.getStatus());
        assertEquals("application/problem+json;charset=UTF-8", response.getContentType());
        JSONAssert.assertEquals(EXPECTED_BODY, response.getContentAsString(), true);
        assertNull(chain.getRequest());
        assertExpiredCookieSent(response);
    }

    @Test
    void 登入請求不檢查token直接放行() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        request.setCookies(new Cookie("haru-token", "bad"));
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = doFilter(request, chain);

        assertEquals(200, response.getStatus());
        assertEquals("/login", ((MockHttpServletRequest) chain.getRequest()).getRequestURI());
        verify(jwtSvc, never()).parseToken(any());
    }

    private static final String HASH = "$2a$10$storedhash";

    private Claims claimsWith(String pk, String pwdFp) {
        Claims claims = mock(Claims.class);
        when(claims.get("adminname")).thenReturn("店長");
        when(claims.get("logindate")).thenReturn("today");
        when(claims.get("account")).thenReturn("boss");
        when(claims.get("adminpk")).thenReturn(pk);
        when(claims.get("pwdfp")).thenReturn(pwdFp);
        return claims;
    }

    private void storedAdmin(String pk, String passwordHash) {
        LoginEntity admin = new LoginEntity();
        admin.pk = pk;
        admin.pwd = passwordHash;
        admin.status = ActiveStatus.ACTIVE;
        when(loginRepository.findById(pk)).thenReturn(Optional.of(admin));
    }

    private MockHttpServletRequest requestWith(Claims claims) {
        when(jwtSvc.parseToken("ok")).thenReturn(claims);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/pet/list");
        request.setCookies(new Cookie("haru-token", "ok"));
        return request;
    }

    /** 帶 token 打受保護的路徑；回傳 response，並把後續流程看到的登入資訊放進 seen（沒放行則維持 null）。 */
    private MockHttpServletResponse call(Claims claims, AtomicReference<AdminInfoDto> seen)
            throws Exception {
        return doFilter(
                requestWith(claims),
                new MockFilterChain() {
                    @Override
                    public void doFilter(ServletRequest req, ServletResponse res) {
                        seen.set(AdminInfo.get());
                    }
                });
    }

    @Test
    void 帳號存在且密碼指紋相符時放行並把登入資訊放進AdminInfo() throws Exception {
        storedAdmin("ad1", HASH);
        AtomicReference<AdminInfoDto> seen = new AtomicReference<>();
        AtomicReference<Authentication> auth = new AtomicReference<>();

        MockHttpServletResponse response =
                doFilter(
                        requestWith(claimsWith("ad1", PasswordFingerprint.of(HASH))),
                        new MockFilterChain() {
                            @Override
                            public void doFilter(ServletRequest req, ServletResponse res) {
                                seen.set(AdminInfo.get());
                                auth.set(SecurityContextHolder.getContext().getAuthentication());
                            }
                        });

        assertEquals(200, response.getStatus());
        assertEquals("boss", seen.get().getAccount());
        assertEquals("ad1", seen.get().getPk());
        assertTrue(auth.get().isAuthenticated());
        assertEquals(seen.get(), auth.get().getPrincipal());
        assertNull(AdminInfo.get());
    }

    @Test
    void 登入後密碼被改過_指紋對不上回401() throws Exception {
        storedAdmin("ad1", "$2a$10$newhashafterreset");
        AtomicReference<AdminInfoDto> seen = new AtomicReference<>();

        MockHttpServletResponse response =
                call(claimsWith("ad1", PasswordFingerprint.of(HASH)), seen);

        assertEquals(401, response.getStatus());
        JSONAssert.assertEquals(EXPECTED_BODY, response.getContentAsString(), true);
        assertNull(seen.get());
        assertExpiredCookieSent(response);
    }

    @Test
    void 帳號已停用回401_並清除cookie() throws Exception {
        storedAdmin("ad1", HASH);
        loginRepository.findById("ad1").get().status = ActiveStatus.INACTIVE;
        AtomicReference<AdminInfoDto> seen = new AtomicReference<>();

        MockHttpServletResponse response =
                call(claimsWith("ad1", PasswordFingerprint.of(HASH)), seen);

        assertEquals(401, response.getStatus());
        assertNull(seen.get());
        assertExpiredCookieSent(response);
    }

    @Test
    void 帳號已被刪除回401() throws Exception {
        when(loginRepository.findById("ad1")).thenReturn(Optional.empty());
        AtomicReference<AdminInfoDto> seen = new AtomicReference<>();

        MockHttpServletResponse response =
                call(claimsWith("ad1", PasswordFingerprint.of(HASH)), seen);

        assertEquals(401, response.getStatus());
        assertNull(seen.get());
        assertExpiredCookieSent(response);
    }

    @Test
    void 舊token缺少密碼指紋或pk_回401() throws Exception {
        AtomicReference<AdminInfoDto> seen = new AtomicReference<>();

        assertEquals(401, call(claimsWith("ad1", null), seen).getStatus());
        assertEquals(401, call(claimsWith(null, "abc"), seen).getStatus());
        assertNull(seen.get());
        verify(loginRepository, never()).findById(any());
    }

    @Test
    void 缺少姓名或帳號等其他欄位也回401_且不查資料庫() throws Exception {
        Claims claims = claimsWith("ad1", PasswordFingerprint.of(HASH));
        when(claims.get("adminname")).thenReturn(null);

        MockHttpServletResponse response = call(claims, new AtomicReference<>());

        assertEquals(401, response.getStatus());
        verify(loginRepository, never()).findById(any());
    }

    @Test
    void 資料庫故障不被誤判成未登入_例外往上拋() {
        when(loginRepository.findById("ad1")).thenThrow(new IllegalStateException("db down"));

        assertThrows(
                IllegalStateException.class,
                () ->
                        call(
                                claimsWith("ad1", PasswordFingerprint.of(HASH)),
                                new AtomicReference<>()));
    }
}
