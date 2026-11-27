package io.github.kuoyc97.haruhipet.svcorder;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum SvcorderStatus {
    OPEN,
    COMPLETED,
    CANCELLED;

    @JsonCreator
    public static SvcorderStatus from(String value) {
        return switch (value) {
            case "OPEN" -> OPEN;
            case "COMPLETED" -> COMPLETED;
            case "CANCELLED" -> CANCELLED;
            default -> throw new IllegalArgumentException("狀態只允許 OPEN、COMPLETED 或 CANCELLED");
        };
    }
}
