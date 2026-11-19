package com.example.haruhi.pet;

import com.example.haruhi.core.graphql.Keyword;
import com.example.haruhi.core.graphql.Sortable;
import com.example.haruhi.pet.quote.MemberDependEntity;
import com.example.haruhi.pet.quote.SpeciesDependEntity;
import com.example.haruhi.pet.quote.VarietyDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 毛孩的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢，關聯以 LEFT JOIN FETCH 一次取齊。欄位見 PetBase。 */
@Entity
@Immutable
@Table(name = "pet")
public class PetQry extends PetBase {

    @Keyword("name")
    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "memberuid", insertable = false, updatable = false)
    public MemberDependEntity member;

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "varietyuid", insertable = false, updatable = false)
    public VarietyDependEntity variety;
}
