package io.github.kuoyc97.haruhipet.jwt;

import java.time.Duration;
import org.springframework.http.ResponseCookie;

/** 存放 JWT 的 cookie。名稱與屬性集中在這裡，登入、登出、JwtFilter 清除失效 token 才不會各寫一份而對不上。 */
public final class AuthCookie {

    public static final String NAME = "haru-token";

    /** 登入有效期：cookie 與 JWT 共用，兩者同時過期。 */
    public static final Duration TTL = Duration.ofHours(24);

    private AuthCookie() {}

    /** 登入時簽發的 cookie。 */
    public static ResponseCookie issued(String token, boolean secure) {
        return builder(token, secure).maxAge(TTL).build();
    }

    /** 立即過期的 cookie，瀏覽器收到後會刪掉。屬性（path、SameSite、Secure）須與登入時簽發的一致才蓋得掉。 */
    public static ResponseCookie expired(boolean secure) {
        return builder("", secure).maxAge(0).build();
    }

    private static ResponseCookie.ResponseCookieBuilder builder(String value, boolean secure) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .path("/")
                .sameSite("Strict");
    }
}
