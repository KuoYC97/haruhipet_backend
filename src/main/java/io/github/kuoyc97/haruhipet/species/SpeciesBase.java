package io.github.kuoyc97.haruhipet.species;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.VersionedEntity;
import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import io.github.kuoyc97.haruhipet.core.graphql.Keyword;
import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * species 表的欄位對應，SpeciesEntity（REST 存取）與 SpeciesQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 SpeciesQry 生效。
 */
@MappedSuperclass
public abstract class SpeciesBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "種類代碼為必填")
    @Size(max = 4, message = "種類代碼不可超過 4 個字")
    @Column(name = "speciesid")
    public String speciesId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "種類名稱為必填")
    @Size(max = 24, message = "種類名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @Sortable
    @NotNull(message = "種類狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
