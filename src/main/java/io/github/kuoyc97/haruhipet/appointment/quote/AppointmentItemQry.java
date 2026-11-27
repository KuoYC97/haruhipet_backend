package io.github.kuoyc97.haruhipet.appointment.quote;

import io.github.kuoyc97.haruhipet.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 預約服務項目（唯讀），供 GraphQL 預約列表以 @BatchMapping 一次查詢整頁的服務項目。 */
@Entity
@Immutable
@Table(name = "appointment_item")
public class AppointmentItemQry extends BaseEntity {

    @Column(name = "appointmentuid")
    public String appointmentUid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "basicsvcuid", insertable = false, updatable = false)
    public BasicsvcDependEntity basicsvc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "extrasvcuid", insertable = false, updatable = false)
    public ExtrasvcDependEntity extrasvc;

    @Column(name = "svctype")
    public String svcType;

    @Column(name = "basicsvcuid")
    public String basicsvcUid;

    @Column(name = "extrasvcuid")
    public String extrasvcUid;
}
