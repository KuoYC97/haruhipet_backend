package io.github.kuoyc97.haruhipet.core;

import com.fasterxml.jackson.annotation.JsonCreator;

/** 主檔的啟用／停用狀態（有 status 欄位的表共用）。預約、服務訂單的流程狀態另有各自的列舉。 */
public enum ActiveStatus {
    ACTIVE,
    INACTIVE;

    /**
     * 只接受完全相符的名稱。少了這個，Jackson 會把數字字串當成 enum 序號—— 舊值 "1" 會被解讀成 ordinal 1（INACTIVE），語意與它原本代表的「啟用」相反。
     */
    @JsonCreator
    public static ActiveStatus from(String value) {
        return switch (value) {
            case "ACTIVE" -> ACTIVE;
            case "INACTIVE" -> INACTIVE;
            default -> throw new IllegalArgumentException("狀態只允許 ACTIVE 或 INACTIVE");
        };
    }
}
