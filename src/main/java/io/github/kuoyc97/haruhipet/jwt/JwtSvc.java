package io.github.kuoyc97.haruhipet.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import jakarta.annotation.PostConstruct;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtSvc {
    /** JWT 內容的欄位名稱；簽發（本類別）與驗證（JwtFilter）共用，改名只改這裡。 */
    public static final String CLAIM_ADMIN_NAME = "adminname";

    public static final String CLAIM_LOGIN_DATE = "logindate";
    public static final String CLAIM_ACCOUNT = "account";
    public static final String CLAIM_ADMIN_PK = "adminpk";
    public static final String CLAIM_PWD_FINGERPRINT = "pwdfp";

    private PrivateKey privateKey;
    private PublicKey publicKey;

    // 金鑰內容（DER 經 Base64 編碼）由環境變數提供，本機寫在 .env
    @Value("${JWT_PRIVATE_KEY}")
    private String privateKeyBase64;

    @Value("${JWT_PUBLIC_KEY}")
    private String publicKeyBase64;

    // 當 Spring 啟動並建立此 Bean 後，自動執行此方法
    @PostConstruct
    public void init() {
        try {
            this.privateKey = loadPrivateKey();
            this.publicKey = loadPublicKey();
            System.out.println("JWT 金鑰已成功載入至記憶體");
        } catch (Exception e) {
            throw new RuntimeException("無法初始化 JWT 金鑰", e);
        }
    }

    // 讀取公鑰
    public PublicKey getPublicKey() {
        return this.publicKey;
    }

    public String generateJwt(JwtParams params) {
        // 建立Jwt
        String jwt =
                Jwts.builder()
                        .subject(params.adminName)
                        .claim(CLAIM_ADMIN_NAME, params.adminName)
                        .claim(CLAIM_LOGIN_DATE, params.loginDate)
                        .claim(CLAIM_ACCOUNT, params.account)
                        .claim(CLAIM_ADMIN_PK, params.pk)
                        .claim(CLAIM_PWD_FINGERPRINT, params.pwdFp)
                        .issuedAt(new Date())
                        .expiration(
                                new Date(System.currentTimeMillis() + AuthCookie.TTL.toMillis()))
                        .signWith(this.privateKey, Jwts.SIG.RS512)
                        .compact();

        return jwt;
    }

    // 解析jwt內容
    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(this.publicKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new RuntimeException("Token 已過期", e);
        } catch (JwtException e) {
            throw new RuntimeException("Token 驗證失敗或格式錯誤", e);
        }
    }

    private PrivateKey loadPrivateKey() throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(privateKeyBase64);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }

    private PublicKey loadPublicKey() throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(publicKeyBase64);
        X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(spec);
    }
}
