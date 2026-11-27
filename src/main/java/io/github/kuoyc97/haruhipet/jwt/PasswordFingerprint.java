package io.github.kuoyc97.haruhipet.jwt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 密碼雜湊的短摘要，放進 JWT 讓「改密碼」能讓舊 token 失效：密碼一改，資料庫的雜湊跟著變 （BCrypt 每次雜湊都不同），摘要就對不上。摘要本身無法回推雜湊，JWT
 * 內容可被前端讀取也不外洩密碼。
 */
public final class PasswordFingerprint {

    private static final int BYTES = 8;

    private PasswordFingerprint() {}

    public static String of(String passwordHash) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(String.valueOf(passwordHash).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, BYTES);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("缺少 SHA-256", e);
        }
    }
}
