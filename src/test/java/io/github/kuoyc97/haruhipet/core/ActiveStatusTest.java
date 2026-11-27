package io.github.kuoyc97.haruhipet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** 狀態值只允許 ACTIVE／INACTIVE，舊的 '1'／'0' 不再接受。 */
class ActiveStatusTest {

    @Test
    void 合法值() {
        assertEquals(ActiveStatus.ACTIVE, ActiveStatus.from("ACTIVE"));
        assertEquals(ActiveStatus.INACTIVE, ActiveStatus.from("INACTIVE"));
    }

    @Test
    void 舊值與其他值不接受() {
        IllegalArgumentException ex =
                assertThrows(IllegalArgumentException.class, () -> ActiveStatus.from("1"));
        assertEquals("狀態只允許 ACTIVE 或 INACTIVE", ex.getMessage());
        assertThrows(IllegalArgumentException.class, () -> ActiveStatus.from("0"));
        assertThrows(IllegalArgumentException.class, () -> ActiveStatus.from("active"));
    }
}
