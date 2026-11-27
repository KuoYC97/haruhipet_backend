package io.github.kuoyc97.haruhipet.species.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 種類的體型（唯讀），供 GraphQL 種類選項以 @BatchMapping 一次查詢。欄位見 SpeciesSizeBase。 */
@Entity
@Immutable
@Table(name = "species_size")
public class SpeciesSizeQry extends SpeciesSizeBase {

    @Column(name = "speciesuid")
    public String speciesUid;
}
