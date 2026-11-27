package io.github.kuoyc97.haruhipet.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/** 密碼指紋：同一個雜湊永遠得到同一個指紋，雜湊不同（改過密碼）指紋就不同，且不外洩雜湊。 */
class PasswordFingerprintTest {

    private static final String HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Test
    void 同一個雜湊得到同一個指紋() {
        assertEquals(PasswordFingerprint.of(HASH), PasswordFingerprint.of(HASH));
    }

    @Test
    void 雜湊不同指紋就不同() {
        assertNotEquals(
                PasswordFingerprint.of(HASH), PasswordFingerprint.of(HASH.replace("N9qo", "N9qp")));
    }

    @Test
    void 指紋是固定長度的短摘要且不含雜湊內容() {
        String fingerprint = PasswordFingerprint.of(HASH);

        assertEquals(16, fingerprint.length());
        assertFalse(HASH.contains(fingerprint));
        assertFalse(fingerprint.contains("$2a$"));
    }
}
