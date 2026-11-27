package io.github.kuoyc97.haruhipet.core.graphql;

import java.util.List;

/** 一頁資料與符合條件的總筆數，對應各模組的 GraphQL XxxPage 型別。 */
public record ListPage<T>(List<T> items, int total) {

    public ListPage {
        items = List.copyOf(items);
    }
}
