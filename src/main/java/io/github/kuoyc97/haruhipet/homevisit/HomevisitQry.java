package io.github.kuoyc97.haruhipet.homevisit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 到府費率的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢。欄位見 HomevisitBase。 */
@Entity
@Immutable
@Table(name = "homevisit")
public class HomevisitQry extends HomevisitBase {}
