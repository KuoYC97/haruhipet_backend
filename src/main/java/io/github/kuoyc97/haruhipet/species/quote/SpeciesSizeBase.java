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

/** species_size 表的欄位對應，SizeEntity（隨種類存檔）與 SpeciesSizeQry（GraphQL 唯讀）共用。 */
@MappedSuperclass
public abstract class SpeciesSizeBase extends BaseEntity {

    @NotBlank(message = "體型名稱為必填")
    @Size(max = 24, message = "體型名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @NotNull(message = "體重下限為必填")
    @Digits(integer = 10, fraction = 1, message = "體重下限最多 1 位小數")
    @DecimalMin(value = "0", message = "體重下限須介於 0～999.9")
    @DecimalMax(value = "999.9", message = "體重下限須介於 0～999.9")
    @Column(name = "weightmin")
    public BigDecimal weightMin;

    @NotNull(message = "體型狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
