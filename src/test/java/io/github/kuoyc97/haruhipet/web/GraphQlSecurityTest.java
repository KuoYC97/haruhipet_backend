package io.github.kuoyc97.haruhipet.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.jwt.PasswordFingerprint;
import io.github.kuoyc97.haruhipet.login.LoginEntity;
import io.github.kuoyc97.haruhipet.login.LoginRepository;
import io.github.kuoyc97.haruhipet.pet.PetGraphQlController;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.graphql.autoconfigure.GraphQlAutoConfiguration;
import org.springframework.boot.graphql.autoconfigure.servlet.GraphQlWebMvcAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** /graphql 經過整條 Security filter chain：未登入與 token 失效回 HTTP 401 Problem Details，與 REST 相同。 */
@WebMvcTest(controllers = {PetGraphQlController.class, ProblemDetailErrorController.class})
@ImportAutoConfiguration({GraphQlAutoConfiguration.class, GraphQlWebMvcAutoConfiguration.class})
@Import({SecurityConfig.class, GraphQlExceptionResolver.class})
class GraphQlSecurityTest {

    private static final String EXPECTED_401 =
            "{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"登入已逾期，請重新登入\",\"instance\":\"/graphql\"}";
    private static final String QUERY =
            "{\"query\":\"{ pets(page: 0, size: 20) { items { name } } }\"}";
    private static final String HASH = "$2a$10$storedhash";

    @Autowired private MockMvc mvc;

    @MockitoBean private ListQuerySvc listQuery;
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

        LoginEntity admin = new LoginEntity();
        admin.pk = "ad1";
        admin.pwd = HASH;
        admin.status = ActiveStatus.ACTIVE;
        when(loginRepository.findById("ad1")).thenReturn(Optional.of(admin));
    }

    @Test
    void 未帶cookie回401ProblemDetails() throws Exception {
        mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON).content(QUERY))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType("application/problem+json;charset=UTF-8"))
                .andExpect(content().json(EXPECTED_401, JsonCompareMode.STRICT))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        verify(listQuery, never()).query(any(), any(), any());
    }

    @Test
    void token無效回401ProblemDetails並清cookie() throws Exception {
        when(jwtSvc.parseToken("bad")).thenThrow(new IllegalArgumentException("invalid"));

        mvc.perform(
                        post("/graphql")
                                .cookie(new Cookie("haru-token", "bad"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(QUERY))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(EXPECTED_401, JsonCompareMode.STRICT))
                .andExpect(
                        header().string(
                                        HttpHeaders.SET_COOKIE,
                                        Matchers.allOf(
                                                Matchers.startsWith("haru-token="),
                                                Matchers.containsString("Max-Age=0"))));
        verify(listQuery, never()).query(any(), any(), any());
    }

    @Test
    void token有效時執行查詢() throws Exception {
        validToken("good");
        PetQry pet = new PetQry();
        pet.pk = "p1";
        pet.name = "小白";
        pet.sex = "M";
        pet.status = ActiveStatus.ACTIVE;
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(pet), 1));

        mvc.perform(
                        post("/graphql")
                                .cookie(new Cookie("haru-token", "good"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(QUERY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pets.items[0].name").value("小白"))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }
}
