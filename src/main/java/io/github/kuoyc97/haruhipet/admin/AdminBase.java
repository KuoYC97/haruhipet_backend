package io.github.kuoyc97.haruhipet.admin;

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
 * admin 表的欄位對應（不含密碼），AdminEntity（REST 存取）與 AdminQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 AdminQry 生效。
 */
@MappedSuperclass
public abstract class AdminBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "帳號為必填")
    @Size(max = 32, message = "帳號不可超過 32 個字")
    // 全是空白交給 @NotBlank 回「必填」；其餘只要含空白（頭、尾、中間）就擋下
    @Pattern(regexp = "\\s*|\\S+", message = "帳號不可包含空白")
    @Column(name = "account")
    public String account;

    @Filterable
    @Sortable
    @NotNull(message = "狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "使用者名稱為必填")
    @Size(max = 20, message = "使用者名稱不可超過 20 個字")
    @Column(name = "name")
    public String name;
}
