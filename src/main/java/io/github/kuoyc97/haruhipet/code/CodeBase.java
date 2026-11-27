package io.github.kuoyc97.haruhipet.code;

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
 * code 表的欄位對應，CodeEntity（REST 存取）與 CodeQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為 GraphQL
 * 列表的白名單，只對 CodeQry 生效。
 */
@MappedSuperclass
public abstract class CodeBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "類別代碼為必填")
    @Size(max = 16, message = "類別代碼不可超過 16 個字")
    @Column(name = "codeid")
    public String codeId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "類別名稱為必填")
    @Size(max = 24, message = "類別名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @Sortable
    @NotNull(message = "類別狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
