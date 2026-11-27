package io.github.kuoyc97.haruhipet.login;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.web.ProblemDetailErrorController;
import io.github.kuoyc97.haruhipet.web.SecurityConfig;
import io.jsonwebtoken.Claims;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** 經過整條 Security filter chain 的認證行為：白名單、401 格式、清 cookie、CORS、例外不被當成 401。 */
@WebMvcTest(controllers = {LoginController.class, ProblemDetailErrorController.class})
@Import(SecurityConfig.class)
class LoginControllerTest {

    private static final String EXPECTED_BODY =
            "{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"登入已逾期，請重新登入\",\"instance\":\"/login/api/info\"}";
    private static final String ORIGIN = "http://localhost:4200";
    private static final String HASH = "$2a$10$storedhash";

    @Autowired private MockMvc mvc;

    @MockitoBean private LoginSvc loginSvc;
    @MockitoBean private JwtSvc jwtSvc;
    @MockitoBean private LoginRepository loginRepository;

    private void validToken(String token) {
        Claims claims = Mockito.mock(Claims.class);
        when(claims.get("adminname")).thenReturn("店長");
        when(claims.get("logindate")).thenReturn("today");
        when(claims.get("account")).thenReturn("boss");
        when(claims.get("adminpk")).thenReturn("ad1");
        when(claims.get("pwdfp")).thenReturn(PasswordFingerprint.of(HASH));
        when(jwtSvc.parseToken(token)).thenReturn(claims);
    }

    private void storedAdmin() {
        LoginEntity admin = new LoginEntity();
        admin.pk = "ad1";
        admin.pwd = HASH;
        admin.status = ActiveStatus.ACTIVE;
        when(loginRepository.findById("ad1")).thenReturn(Optional.of(admin));
    }

    @Test
    void 登入不需登入() throws Exception {
        when(loginSvc.login(any())).thenReturn(ResponseEntity.ok(Map.of()));

        mvc.perform(
                        post("/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"account\":\"boss\",\"password\":\"pw\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void 登出不需登入_帶失效cookie也不檢查() throws Exception {
        when(loginSvc.logout()).thenReturn(ResponseEntity.ok().build());

        mvc.perform(get("/login/logout").cookie(new Cookie("haru-token", "bad")))
                .andExpect(status().isOk());
        verify(jwtSvc, never()).parseToken(any());
    }

    @Test
    void 未帶cookie回401ProblemDetails_不清cookie() throws Exception {
        mvc.perform(get("/login/api/info"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType("application/problem+json;charset=UTF-8"))
                .andExpect(content().json(EXPECTED_BODY, JsonCompareMode.STRICT))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        verify(loginSvc, never()).getLoginInfo();
    }

    @Test
    void token無效回401ProblemDetails並清cookie() throws Exception {
        when(jwtSvc.parseToken("bad")).thenThrow(new IllegalArgumentException("invalid"));

        mvc.perform(get("/login/api/info").cookie(new Cookie("haru-token", "bad")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType("application/problem+json;charset=UTF-8"))
                .andExpect(content().json(EXPECTED_BODY, JsonCompareMode.STRICT))
                .andExpect(
                        header().string(
                                        HttpHeaders.SET_COOKIE,
                                        Matchers.allOf(
                                                Matchers.startsWith("haru-token="),
                                                Matchers.containsString("Max-Age=0"))));
        verify(loginSvc, never()).getLoginInfo();
    }

    @Test
    void token有效時進入Controller() throws Exception {
        validToken("ok");
        storedAdmin();
        when(loginSvc.getLoginInfo()).thenReturn(ResponseEntity.ok().build());

        mvc.perform(get("/login/api/info").cookie(new Cookie("haru-token", "ok")))
                .andExpect(status().isOk());
        verify(loginSvc).getLoginInfo();
    }

    @Test
    void 回401時帶CORS_header() throws Exception {
        mvc.perform(get("/login/api/info").header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void OPTIONS預檢不需登入() throws Exception {
        mvc.perform(
                        options("/login/api/info")
                                .header(HttpHeaders.ORIGIN, ORIGIN)
                                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN));
    }

    @Test
    void 查資料庫的例外往上拋_不被當成401() {
        validToken("ok");
        when(loginRepository.findById("ad1")).thenThrow(new IllegalStateException("db down"));

        assertThrows(
                IllegalStateException.class,
                () -> mvc.perform(get("/login/api/info").cookie(new Cookie("haru-token", "ok"))));
    }

    @Test
    void 例外轉到error時不需登入_維持500() throws Exception {
        mvc.perform(
                        get("/error")
                                .with(
                                        request -> {
                                            request.setDispatcherType(DispatcherType.ERROR);
                                            request.setAttribute(
                                                    RequestDispatcher.ERROR_STATUS_CODE, 500);
                                            return request;
                                        }))
                .andExpect(status().isInternalServerError());
    }
}
