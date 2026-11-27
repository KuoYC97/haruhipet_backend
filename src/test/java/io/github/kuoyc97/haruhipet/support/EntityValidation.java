package io.github.kuoyc97.haruhipet.support;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Map;
import java.util.stream.Collectors;

/** Entity 驗證註解的測試輔助。 */
public final class EntityValidation {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    private EntityValidation() {}

    /** 違規欄位路徑 → 訊息（同一欄位多筆違規時取第一筆）。 */
    public static Map<String, String> violations(Object entity) {
        return VALIDATOR.validate(entity).stream()
                .collect(
                        Collectors.toMap(
                                v -> v.getPropertyPath().toString(),
                                v -> v.getMessage(),
                                (a, b) -> a));
    }
}
