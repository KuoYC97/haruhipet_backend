package io.github.kuoyc97.haruhipet.core.graphql;

import java.util.List;

/** 列表查詢的篩選條件（GraphQL input ListFilter）。IN 用 values，IS_NULL／IS_NOT_NULL 不帶值，其餘用 value。 */
public record ListFilter(String field, FilterOp op, String value, List<String> values) {

    public ListFilter {
        values = values == null ? null : List.copyOf(values);
    }
}
