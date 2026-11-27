package io.github.kuoyc97.haruhipet.core;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 各模組 {@code POST /{module}/status} 的 request body（docs/contracts/api-conventions.md §1），S
 * 為該模組的狀態列舉，例： {@code StatusRequest<ActiveStatus>}。pk、status、ver 由前端程式帶入，缺值代表畫面資料過期。
 */
public record StatusRequest<S extends Enum<S>>(
        @NotBlank(message = "資料不完整，請重新載入後再試") String pk,
        @NotNull(message = "資料不完整，請重新載入後再試") S status,
        @NotNull(message = "資料不完整，請重新載入後再試") Integer ver) {}
