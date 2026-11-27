package io.github.kuoyc97.haruhipet.species.quote;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** species_variety 表的欄位對應，VarietyEntity（隨種類存檔）與 SpeciesVarietyQry（GraphQL 唯讀）共用。 */
@MappedSuperclass
public abstract class SpeciesVarietyBase extends BaseEntity {

    @NotBlank(message = "品種名稱為必填")
    @Size(max = 24, message = "品種名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @Digits(integer = 10, fraction = 2, message = "加價金額最多 2 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "加價金額須大於 0 且不超過 99999999.99")
    @DecimalMax(value = "99999999.99", message = "加價金額須大於 0 且不超過 99999999.99")
    @Column(name = "fee")
    public BigDecimal fee;

    /** 建議毛質，值為同種類 species_coat.pk；null 代表不建議。 */
    @Column(name = "coattypeuid")
    public String coattypeUid;

    @NotNull(message = "品種狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
