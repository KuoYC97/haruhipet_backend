package io.github.kuoyc97.haruhipet.svcorder.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "appointment")
public class AppointmentDependEntity {
    @Id
    @Column(name = "pk")
    public String pk;

    @Column(name = "appointmentid")
    public String appointmentId;

    @Column(name = "km")
    public BigDecimal km;
}
