package io.github.kuoyc97.haruhipet.homevisit;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.VersionedEntity;
import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * homevisit 表的欄位對應，HomevisitEntity（REST 存取）與 HomevisitQry（GraphQL 列表）共用。@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 HomevisitQry 生效。
 */
@MappedSuperclass
public abstract class HomevisitBase extends VersionedEntity {

    @Filterable
    @Sortable
    @NotNull(message = "距離下限為必填")
    @Digits(integer = 10, fraction = 1, message = "距離下限最多 1 位小數")
    @DecimalMin(value = "0", message = "距離下限須介於 0～9999.9")
    @DecimalMax(value = "9999.9", message = "距離下限須介於 0～9999.9")
    @Column(name = "kmmin")
    public BigDecimal kmMin;

    @Filterable
    @Sortable
    @NotNull(message = "距離上限為必填")
    @Digits(integer = 10, fraction = 1, message = "距離上限最多 1 位小數")
    @DecimalMin(value = "0", message = "距離上限須介於 0～9999.9")
    @DecimalMax(value = "9999.9", message = "距離上限須介於 0～9999.9")
    @Column(name = "kmmax")
    public BigDecimal kmMax;

    @Filterable
    @Sortable
    @NotNull(message = "費用為必填")
    @Digits(integer = 10, fraction = 2, message = "費用最多 2 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "費用須大於 0 且不超過 99999999.99")
    @DecimalMax(value = "99999999.99", message = "費用須大於 0 且不超過 99999999.99")
    @Column(name = "fee")
    public BigDecimal fee;

    @Filterable
    @Sortable
    @NotNull(message = "狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
