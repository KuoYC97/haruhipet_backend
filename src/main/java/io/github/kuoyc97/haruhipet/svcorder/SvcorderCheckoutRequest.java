package io.github.kuoyc97.haruhipet.svcorder;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** payMethod 空白只回報「必填」，故 @Pattern 放行空白。 */
public record SvcorderCheckoutRequest(
        @NotBlank(message = "資料不完整，請重新載入後再試") String pk,
        @NotBlank(message = "付款方式為必填")
                @Pattern(regexp = "\\s*|CASH|TRANSFER|LINEPAY", message = "付款方式的值不正確")
                String payMethod,
        @NotNull(message = "資料不完整，請重新載入後再試") Integer ver) {}
