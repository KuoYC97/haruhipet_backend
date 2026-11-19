package com.example.haruhi.appointment.quote;

import com.example.haruhi.appointment.AppointmentEntity;
import com.example.haruhi.core.BaseEntity;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "appointment_item")
public class AppointmentItemEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "appointmentuid")
    @JsonBackReference("items")
    public AppointmentEntity appointment;

    /** 唯讀：服務名稱，存檔以 basicsvcUid／extrasvcUid 為準。 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "basicsvcuid", insertable = false, updatable = false)
    public BasicsvcDependEntity basicsvc;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "extrasvcuid", insertable = false, updatable = false)
    public ExtrasvcDependEntity extrasvc;

    @Column(name = "svctype")
    public String svcType;

    @Column(name = "basicsvcuid")
    public String basicsvcUid;

    @Column(name = "extrasvcuid")
    public String extrasvcUid;
}
