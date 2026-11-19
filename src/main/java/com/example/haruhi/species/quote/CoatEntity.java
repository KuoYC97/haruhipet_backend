package com.example.haruhi.species.quote;

import com.example.haruhi.species.SpeciesEntity;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 種類的毛質，跟著所屬種類（SpeciesEntity）一起存檔。欄位見 SpeciesCoatBase。 */
@Entity
@Table(name = "species_coat")
public class CoatEntity extends SpeciesCoatBase {

    @ManyToOne
    @JoinColumn(name = "speciesuid")
    @JsonBackReference("coats")
    public SpeciesEntity species;
}
