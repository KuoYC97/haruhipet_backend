package io.github.kuoyc97.haruhipet.code;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 共用代碼類別的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢。欄位見 CodeBase。 */
@Entity
@Immutable
@Table(name = "code")
public class CodeQry extends CodeBase {}
