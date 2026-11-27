package io.github.kuoyc97.haruhipet.appointment;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum AppointmentStatus {
    BOOKED,
    ARRIVED,
    CANCELLED,
    NO_SHOW;

    @JsonCreator
    public static AppointmentStatus from(String value) {
        return switch (value) {
            case "BOOKED" -> BOOKED;
            case "ARRIVED" -> ARRIVED;
            case "CANCELLED" -> CANCELLED;
            case "NO_SHOW" -> NO_SHOW;
            default ->
                    throw new IllegalArgumentException("狀態只允許 BOOKED、ARRIVED、CANCELLED 或 NO_SHOW");
        };
    }
}
