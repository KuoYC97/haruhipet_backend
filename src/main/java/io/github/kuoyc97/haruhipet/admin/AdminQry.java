package io.github.kuoyc97.haruhipet.admin;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 管理員的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢；不對應密碼欄位。欄位見 AdminBase。 */
@Entity
@Immutable
@Table(name = "admin")
public class AdminQry extends AdminBase {}
