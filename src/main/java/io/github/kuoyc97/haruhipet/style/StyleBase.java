package io.github.kuoyc97.haruhipet.style;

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
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * style 表的欄位對應，StyleEntity（REST 存取）與 StyleQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 StyleQry 生效。
 */
@MappedSuperclass
public abstract class StyleBase extends VersionedEntity {

    @Filterable
    @NotBlank(message = "適用種類為必填")
    @Column(name = "speciesuid")
    public String speciesUid;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "部位名稱為必填")
    @Size(max = 24, message = "部位名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @Sortable
    @NotNull(message = "選取方式為必填")
    @Pattern(regexp = "[YN]", message = "選取方式只允許 Y 或 N")
    @Column(name = "ismulti")
    public String isMulti;

    @Filterable
    @Sortable
    @NotNull(message = "排序為必填")
    @Column(name = "seq")
    public Integer seq;

    @Filterable
    @Sortable
    @NotNull(message = "狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
