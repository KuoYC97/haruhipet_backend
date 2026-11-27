package io.github.kuoyc97.haruhipet.core.graphql;

/** 列表查詢的排序（GraphQL input ListSort）。 */
public record ListSort(String field, SortDirection direction) {}
