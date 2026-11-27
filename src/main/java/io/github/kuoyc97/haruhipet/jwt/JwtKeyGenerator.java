package io.github.kuoyc97.haruhipet.jwt;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

// AI生成
// 產生新的 JWT 金鑰對並寫入專案根目錄的 .env（取代既有的 JWT_ 兩行）；金鑰內容不輸出到畫面
public class JwtKeyGenerator {
    public static void main(String[] args) {
        try {
            // 1. 初始化 RSA 產生器
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(2048);
            KeyPair keyPair = keyPairGenerator.generateKeyPair();

            // 2. 私鑰 (PKCS#8) 與公鑰 (X.509) 以 Base64 編碼，格式與 JwtSvc 讀取的環境變數一致
            Base64.Encoder encoder = Base64.getEncoder();
            String privateLine =
                    "JWT_PRIVATE_KEY=" + encoder.encodeToString(keyPair.getPrivate().getEncoded());
            String publicLine =
                    "JWT_PUBLIC_KEY=" + encoder.encodeToString(keyPair.getPublic().getEncoded());

            // 3. 保留 .env 其餘內容，移除舊金鑰後寫入新金鑰
            Path env = Path.of(".env");
            List<String> lines = new ArrayList<>();
            if (Files.exists(env)) {
                for (String line : Files.readAllLines(env, StandardCharsets.UTF_8)) {
                    if (!line.startsWith("JWT_PRIVATE_KEY=")
                            && !line.startsWith("JWT_PUBLIC_KEY=")) {
                        lines.add(line);
                    }
                }
            }
            lines.add(privateLine);
            lines.add(publicLine);
            Files.write(env, lines, StandardCharsets.UTF_8);
            Files.setPosixFilePermissions(env, PosixFilePermissions.fromString("rw-------"));

            System.out.println("已寫入新的 JWT 金鑰至 " + env.toAbsolutePath() + "，重啟後端後生效，現有登入會全部失效。");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
