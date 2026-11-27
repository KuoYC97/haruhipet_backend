package io.github.kuoyc97.haruhipet.svcorder;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 只帶 pk 與 ver 的請求：從預約開單（預約的 pk、ver）、通知取件（訂單的 pk、ver）。 */
public record SvcorderVerRequest(
        @NotBlank(message = "資料不完整，請重新載入後再試") String pk,
        @NotNull(message = "資料不完整，請重新載入後再試") Integer ver) {}
