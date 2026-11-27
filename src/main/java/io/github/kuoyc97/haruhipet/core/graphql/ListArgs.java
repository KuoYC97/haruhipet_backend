package io.github.kuoyc97.haruhipet.core.graphql;

import java.util.List;

/** 列表查詢的參數，以 @Arguments 綁定 GraphQL 查詢的全部參數；格式見 docs/contracts/api-conventions.md §5。 */
public record ListArgs(
        String keyword,
        boolean includeInactive,
        List<ListFilter> filters,
        ListSort sort,
        int page,
        int size) {

    public ListArgs {
        filters = filters == null ? null : List.copyOf(filters);
    }
}
