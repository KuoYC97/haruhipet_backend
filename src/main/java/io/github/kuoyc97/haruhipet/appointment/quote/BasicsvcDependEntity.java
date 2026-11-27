package io.github.kuoyc97.haruhipet.appointment.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "basicsvc")
public class BasicsvcDependEntity {
    @Id
    @Column(name = "pk")
    public String pk;

    @Column(name = "basicsvcid")
    public String basicsvcId;

    @Column(name = "name")
    public String name;

    @Column(name = "speciesuid")
    public String speciesUid;
}
