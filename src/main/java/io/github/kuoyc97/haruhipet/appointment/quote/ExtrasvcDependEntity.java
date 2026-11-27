package io.github.kuoyc97.haruhipet.appointment.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "extrasvc")
public class ExtrasvcDependEntity {
    @Id
    @Column(name = "pk")
    public String pk;

    @Column(name = "extrasvcid")
    public String extrasvcId;

    @Column(name = "name")
    public String name;

    @Column(name = "speciesuid")
    public String speciesUid;
}
