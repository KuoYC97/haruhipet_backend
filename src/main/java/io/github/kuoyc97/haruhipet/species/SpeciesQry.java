package io.github.kuoyc97.haruhipet.species;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * 種類的 GraphQL 列表（唯讀），由 ListQuerySvc 或 SpeciesQryRepository 查詢。體型、品種、毛質由 SpeciesGraphQlController
 * 以 @BatchMapping 對整批種類一次查詢。欄位見 SpeciesBase。
 */
@Entity
@Immutable
@Table(name = "species")
public class SpeciesQry extends SpeciesBase {}
