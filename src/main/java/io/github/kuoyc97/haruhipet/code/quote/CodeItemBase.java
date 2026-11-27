package io.github.kuoyc97.haruhipet.code.quote;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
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
 * code_item 表的欄位對應，ItemEntity（隨類別存檔）與 CodeItemQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 CodeItemQry 生效。
 */
@MappedSuperclass
public abstract class CodeItemBase extends BaseEntity {

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "代碼為必填")
    @Size(max = 16, message = "代碼不可超過 16 個字")
    @Column(name = "codeitemid")
    public String codeItemId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "代碼名稱為必填")
    @Size(max = 24, message = "代碼名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @Sortable
    @NotNull(message = "排序序號為必填")
    @Column(name = "seq")
    public Integer seq;

    @Filterable
    @Sortable
    @NotNull(message = "代碼狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
