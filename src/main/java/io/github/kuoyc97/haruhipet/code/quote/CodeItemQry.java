package io.github.kuoyc97.haruhipet.code.quote;

import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 代碼明細的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢。欄位見 CodeItemBase。 */
@Entity
@Immutable
@Table(name = "code_item")
public class CodeItemQry extends CodeItemBase {

    @Filterable
    @Column(name = "codeuid")
    public String codeUid;
}
