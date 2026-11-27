package io.github.kuoyc97.haruhipet.pet.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "species")
public class SpeciesDependEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "pk")
    public String pk;

    @Column(name = "speciesid")
    public String speciesId;

    @Column(name = "name")
    public String name;
}
