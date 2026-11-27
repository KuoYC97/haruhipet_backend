package io.github.kuoyc97.haruhipet.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 簽發的 token 以 RS512 簽章，欄位與效期在解析後完整還原。 */
class JwtSvcTest {

    private KeyPair keys;
    private JwtSvc svc;

    private static KeyPair rsaKeyPair() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    /** 以指定金鑰建立 JwtSvc，金鑰格式與 .env 相同（DER 經 Base64 編碼）。 */
    private static JwtSvc svcWith(KeyPair keys) {
        JwtSvc jwtSvc = new JwtSvc();
        Base64.Encoder encoder = Base64.getEncoder();
        ReflectionTestUtils.setField(
                jwtSvc, "privateKeyBase64", encoder.encodeToString(keys.getPrivate().getEncoded()));
        ReflectionTestUtils.setField(
                jwtSvc, "publicKeyBase64", encoder.encodeToString(keys.getPublic().getEncoded()));
        jwtSvc.init();
        return jwtSvc;
    }

    private static JwtParams params() {
        JwtParams params = new JwtParams();
        params.adminName = "店長";
        params.loginDate = "2026-11-09 10:30:00";
        params.account = "boss";
        params.pk = "ad1";
        params.pwdFp = "fp123";
        return params;
    }

    @BeforeEach
    void setUp() throws NoSuchAlgorithmException {
        keys = rsaKeyPair();
        svc = svcWith(keys);
    }

    @Test
    void 簽章演算法為RS512() {
        String token = svc.generateJwt(params());

        String alg =
                Jwts.parser()
                        .verifyWith(svc.getPublicKey())
                        .build()
                        .parseSignedClaims(token)
                        .getHeader()
                        .getAlgorithm();
        assertEquals("RS512", alg);
    }

    @Test
    void 解析後各欄位完整還原() {
        Claims claims = svc.parseToken(svc.generateJwt(params()));

        assertEquals("店長", claims.getSubject());
        assertEquals("店長", claims.get(JwtSvc.CLAIM_ADMIN_NAME));
        assertEquals("2026-11-09 10:30:00", claims.get(JwtSvc.CLAIM_LOGIN_DATE));
        assertEquals("boss", claims.get(JwtSvc.CLAIM_ACCOUNT));
        assertEquals("ad1", claims.get(JwtSvc.CLAIM_ADMIN_PK));
        assertEquals("fp123", claims.get(JwtSvc.CLAIM_PWD_FINGERPRINT));
    }

    @Test
    void 效期等於AuthCookie的TTL() {
        Claims claims = svc.parseToken(svc.generateJwt(params()));

        long lifetimeMillis = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        Duration diff = Duration.ofMillis(lifetimeMillis).minus(AuthCookie.TTL).abs();
        assertTrue(diff.compareTo(Duration.ofSeconds(1)) <= 0);
    }

    @Test
    void 其他金鑰簽的token驗證失敗() throws NoSuchAlgorithmException {
        String foreignToken = svcWith(rsaKeyPair()).generateJwt(params());

        assertThrows(RuntimeException.class, () -> svc.parseToken(foreignToken));
    }

    @Test
    void 同金鑰簽發但已過期的token驗證失敗() {
        long now = System.currentTimeMillis();
        String expiredToken =
                Jwts.builder()
                        .subject("店長")
                        .issuedAt(new Date(now - AuthCookie.TTL.toMillis() - 60_000))
                        .expiration(new Date(now - 60_000))
                        .signWith(keys.getPrivate(), Jwts.SIG.RS512)
                        .compact();

        RuntimeException ex =
                assertThrows(RuntimeException.class, () -> svc.parseToken(expiredToken));
        assertTrue(ex.getCause() instanceof ExpiredJwtException);
    }
}
