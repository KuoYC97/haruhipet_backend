package io.github.kuoyc97.haruhipet.species.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 種類的品種（唯讀），供 GraphQL 種類選項以 @BatchMapping 一次查詢。欄位見 SpeciesVarietyBase。 */
@Entity
@Immutable
@Table(name = "species_variety")
public class SpeciesVarietyQry extends SpeciesVarietyBase {

    @Column(name = "speciesuid")
    public String speciesUid;
}
