package io.github.kuoyc97.haruhipet.member;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 會員的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢。欄位見 MemberBase。 */
@Entity
@Immutable
@Table(name = "member")
public class MemberQry extends MemberBase {}
