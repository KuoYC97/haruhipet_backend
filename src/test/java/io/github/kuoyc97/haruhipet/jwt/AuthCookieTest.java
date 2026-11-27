package io.github.kuoyc97.haruhipet.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

/** 清除用的 cookie 屬性要與登入簽發的一致，瀏覽器才會把原本那顆蓋掉。 */
class AuthCookieTest {

    @Test
    void 清除用cookie立即過期_屬性與登入簽發的一致() {
        ResponseCookie cookie = AuthCookie.expired(true);

        assertEquals("haru-token", cookie.getName());
        assertEquals("", cookie.getValue());
        assertEquals(0, cookie.getMaxAge().getSeconds());
        assertEquals("/", cookie.getPath());
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.isSecure());
        assertEquals("Strict", cookie.getSameSite());
    }

    @Test
    void secure依設定帶入() {
        assertEquals(false, AuthCookie.expired(false).isSecure());
        assertEquals(false, AuthCookie.issued("token", false).isSecure());
    }

    @Test
    void 登入cookie帶token_效期為TTL_其餘屬性與清除用cookie一致() {
        ResponseCookie issued = AuthCookie.issued("token", true);
        ResponseCookie expired = AuthCookie.expired(true);

        assertEquals("token", issued.getValue());
        assertEquals(AuthCookie.TTL, issued.getMaxAge());
        assertEquals(expired.getName(), issued.getName());
        assertEquals(expired.getPath(), issued.getPath());
        assertEquals(expired.isHttpOnly(), issued.isHttpOnly());
        assertEquals(expired.isSecure(), issued.isSecure());
        assertEquals(expired.getSameSite(), issued.getSameSite());
    }
}
