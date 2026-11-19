package com.example.haruhi.style;

import com.example.haruhi.core.graphql.Sortable;
import com.example.haruhi.pet.quote.SpeciesDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * 造型部位的 GraphQL 列表（唯讀），由 ListQuerySvc 或 StyleQryRepository 查詢。選項由 StyleGraphQlController
 * 以 @BatchMapping 對整批部位 一次查詢。欄位見 StyleBase。
 */
@Entity
@Immutable
@Table(name = "style")
public class StyleQry extends StyleBase {

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
