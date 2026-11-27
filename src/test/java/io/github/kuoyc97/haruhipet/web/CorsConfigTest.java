package io.github.kuoyc97.haruhipet.web;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.login.LoginController;
import io.github.kuoyc97.haruhipet.login.LoginRepository;
import io.github.kuoyc97.haruhipet.login.LoginSvc;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 允許的前端來源由 app.cors.allowed-origins 設定（docs/contracts/api-conventions.md §3）；預設值的行為見
 * LoginControllerTest。
 */
@WebMvcTest(controllers = {LoginController.class, ProblemDetailErrorController.class})
@Import(SecurityConfig.class)
@TestPropertySource(
        properties = "app.cors.allowed-origins=https://erp.example, http://other.example")
class CorsConfigTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private LoginSvc loginSvc;
    @MockitoBean private JwtSvc jwtSvc;
    @MockitoBean private LoginRepository loginRepository;

    private org.springframework.test.web.servlet.ResultActions preflight(String origin)
            throws Exception {
        return mvc.perform(
                options("/login/api/info")
                        .header(HttpHeaders.ORIGIN, origin)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"));
    }

    @Test
    void 設定的每個來源都允許且帶credentials() throws Exception {
        for (String origin : List.of("https://erp.example", "http://other.example")) {
            preflight(origin)
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
                    .andExpect(
                            header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
        }
    }

    @Test
    void 未設定的來源被拒() throws Exception {
        preflight("http://localhost:4200")
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void 空白或星號啟動即失敗() {
        assertThrows(
                IllegalStateException.class,
                () -> SecurityConfig.corsConfigurationSource(List.of()));
        assertThrows(
                IllegalStateException.class,
                () -> SecurityConfig.corsConfigurationSource(List.of(" ")));
        assertThrows(
                IllegalStateException.class,
                () -> SecurityConfig.corsConfigurationSource(List.of("*")));
    }
}
