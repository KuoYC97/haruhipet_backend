package io.github.kuoyc97.haruhipet.core.graphql;

/** 篩選運算子。LIKE 為「包含」且不分大小寫。 */
public enum FilterOp {
    EQ,
    NE,
    LIKE,
    GT,
    GTE,
    LT,
    LTE,
    IN,
    IS_NULL,
    IS_NOT_NULL
}
