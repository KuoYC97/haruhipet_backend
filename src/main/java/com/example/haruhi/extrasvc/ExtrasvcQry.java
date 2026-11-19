package com.example.haruhi.extrasvc;

import com.example.haruhi.core.graphql.Sortable;
import com.example.haruhi.pet.quote.SpeciesDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 加價服務的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢，關聯以 LEFT JOIN FETCH 一次取齊。欄位見 ExtrasvcBase。 */
@Entity
@Immutable
@Table(name = "extrasvc")
public class ExtrasvcQry extends ExtrasvcBase {

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
