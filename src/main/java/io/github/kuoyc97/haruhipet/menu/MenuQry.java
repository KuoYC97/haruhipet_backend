package io.github.kuoyc97.haruhipet.menu;

import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Immutable;

/**
 * 選單節點的 GraphQL 列表（唯讀），由 ListQuerySvc 或 MenuQryRepository 查詢。上層節點由 MenuGraphQlController
 * 以 @BatchMapping 對整頁一次查詢。欄位見 MenuBase。
 */
@Entity
@Immutable
@Table(name = "menu")
public class MenuQry extends MenuBase {

    /** 查詢頁預設排序用：第一層節點（parentid 為 null）排在最前，資料庫預設會把 null 排到最後 */
    @Sortable
    @Formula("coalesce(parentid, '')")
    public String parentSortKey;
}
