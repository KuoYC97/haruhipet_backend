package io.github.kuoyc97.haruhipet.web;

import io.github.kuoyc97.haruhipet.filter.JwtFilter;
import io.github.kuoyc97.haruhipet.jwt.JwtSvc;
import io.github.kuoyc97.haruhipet.login.LoginRepository;
import jakarta.servlet.DispatcherType;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    /** 不需登入的端點。授權規則與 JwtFilter（不檢查 token）共用這一份。 */
    public static final RequestMatcher PUBLIC_ENDPOINTS =
            new OrRequestMatcher(
                    PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/login"),
                    PathPatternRequestMatcher.withDefaults()
                            .matcher(HttpMethod.GET, "/login/logout"));

    /** 與 MVC 相同的 Jackson 轉換器（已註冊 ProblemDetail 的序列化規則），Security 層不經 MVC 也輸出相同格式。 */
    private static final JacksonJsonHttpMessageConverter PROBLEM_CONVERTER =
            new JacksonJsonHttpMessageConverter();

    private static final MediaType PROBLEM_JSON_UTF8 =
            new MediaType(MediaType.APPLICATION_PROBLEM_JSON, StandardCharsets.UTF_8);

    /**
     * 401 回應，格式與 ApiExceptionHandler 相同的 Problem Details（見 docs/contracts/api-conventions.md
     * §2）。未登入與 token 失效都由這裡輸出。
     */
    public static AuthenticationEntryPoint unauthorizedEntryPoint() {
        return (request, response, authException) -> {
            ProblemDetail problem =
                    ProblemDetail.forStatusAndDetail(
                            HttpStatus.UNAUTHORIZED,
                            ApiExceptionHandler.detailFor(HttpStatus.UNAUTHORIZED));
            problem.setInstance(URI.create(request.getRequestURI()));
            ServletServerHttpResponse output = new ServletServerHttpResponse(response);
            output.setStatusCode(HttpStatus.UNAUTHORIZED);
            PROBLEM_CONVERTER.write(problem, PROBLEM_JSON_UTF8, output);
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtSvc jwtSvc,
            LoginRepository loginRepository,
            @Value("${app.cookie.secure}") boolean cookieSecure,
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins)
            throws Exception {
        AuthenticationEntryPoint entryPoint = unauthorizedEntryPoint();
        // 直接 new、不註冊成 Bean：Filter Bean 會被 Spring Boot 另外掛到 Servlet 層，變成跑兩次
        JwtFilter jwtFilter =
                new JwtFilter(jwtSvc, loginRepository, cookieSecure, PUBLIC_ENDPOINTS, entryPoint);

        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource(allowedOrigins)))
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth
                                        // 例外轉到 /error 時會再經過一次 Security；不放行的話 500 會被改寫成 401
                                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(PUBLIC_ENDPOINTS)
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint(entryPoint))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * Security 的 CorsFilter 排在認證之前：401 回應也帶 CORS header，OPTIONS 預檢請求不需登入。 允許的來源由
     * app.cors.allowed-origins 設定（見 docs/contracts/api-conventions.md §3）；前端帶 credentials，不可為 *。
     */
    static CorsConfigurationSource corsConfigurationSource(List<String> allowedOrigins) {
        List<String> origins =
                allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
        if (origins.isEmpty() || origins.contains("*")) {
            throw new IllegalStateException("app.cors.allowed-origins 須列出具體的前端來源，不可為空或 *");
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
