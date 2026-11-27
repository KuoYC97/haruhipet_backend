package io.github.kuoyc97.haruhipet.species.quote;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** species_coat 表的欄位對應，CoatEntity（隨種類存檔）與 SpeciesCoatQry（GraphQL 唯讀）共用。 */
@MappedSuperclass
public abstract class SpeciesCoatBase extends BaseEntity {

    @NotBlank(message = "毛質名稱為必填")
    @Size(max = 24, message = "毛質名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @NotNull(message = "毛質狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
