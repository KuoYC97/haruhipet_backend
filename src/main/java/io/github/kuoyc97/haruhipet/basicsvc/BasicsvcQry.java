package io.github.kuoyc97.haruhipet.basicsvc;

import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import io.github.kuoyc97.haruhipet.pet.quote.SpeciesDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 基本服務的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢，關聯以 LEFT JOIN FETCH 一次取齊。欄位見 BasicsvcBase。 */
@Entity
@Immutable
@Table(name = "basicsvc")
public class BasicsvcQry extends BasicsvcBase {

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
