package io.github.kuoyc97.haruhipet.style.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 造型選項（唯讀），供 GraphQL 造型部位以 @BatchMapping 一次查詢。欄位見 StyleItemBase。 */
@Entity
@Immutable
@Table(name = "style_item")
public class StyleItemQry extends StyleItemBase {

    @Column(name = "styleuid")
    public String styleUid;
}
