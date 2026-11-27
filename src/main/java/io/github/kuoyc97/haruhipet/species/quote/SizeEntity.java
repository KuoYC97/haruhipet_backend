package io.github.kuoyc97.haruhipet.species.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.species.SpeciesEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 種類的體型，跟著所屬種類（SpeciesEntity）一起存檔。欄位見 SpeciesSizeBase。 */
@Entity
@Table(name = "species_size")
public class SizeEntity extends SpeciesSizeBase {

    @ManyToOne
    @JoinColumn(name = "speciesuid")
    @JsonBackReference("sizes")
    public SpeciesEntity species;
}
