package io.github.kuoyc97.haruhipet.menu;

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
 * menu 表的欄位對應，MenuEntity（REST 存取）與 MenuQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為 GraphQL
 * 列表的白名單，只對 MenuQry 生效。
 */
@MappedSuperclass
public abstract class MenuBase extends VersionedEntity {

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

    @Filterable
    @Sortable
    @Size(max = 32, message = "上層節點不可超過 32 個字")
    @Column(name = "parentid")
    public String parentId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "節點代碼為必填")
    @Size(max = 32, message = "節點代碼不可超過 32 個字")
    // 全是空白交給 @NotBlank 回「必填」
    @Pattern(regexp = "\\s*|[a-z0-9_]+", message = "節點代碼只允許小寫英文、數字、底線")
    @Column(name = "nodeid")
    public String nodeId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "顯示名稱為必填")
    @Size(max = 24, message = "顯示名稱不可超過 24 個字")
    @Column(name = "label")
    public String label;

    @Filterable
    @Sortable
    @Size(max = 100, message = "路由路徑不可超過 100 個字")
    @Column(name = "path")
    public String path;

    @NotBlank(message = "圖示為必填")
    @Size(max = 32, message = "圖示不可超過 32 個字")
    @Column(name = "icon")
    public String icon;

    @Size(max = 10, message = "頁面型態不可超過 10 個字")
    @Column(name = "type")
    public String type;
}
