package io.github.kuoyc97.haruhipet.appointment;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * 預約的 GraphQL 列表（唯讀），由 ListQuerySvc 或 AppointmentQryRepository 查詢。毛孩與服務項目不在此對應，由
 * AppointmentGraphQlController 以 @BatchMapping 對整頁一次查詢。欄位見 AppointmentBase。
 */
@Entity
@Immutable
@Table(name = "appointment")
public class AppointmentQry extends AppointmentBase {}
