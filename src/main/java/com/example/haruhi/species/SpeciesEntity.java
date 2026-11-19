package com.example.haruhi.species;

import com.example.haruhi.species.quote.CoatEntity;
import com.example.haruhi.species.quote.SizeEntity;
import com.example.haruhi.species.quote.VarietyEntity;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;

/** 種類的 REST 存取（載入、存檔、停用）。欄位見 SpeciesBase。 */
@Entity
@Table(name = "species")
public class SpeciesEntity extends SpeciesBase {

    @OneToMany(mappedBy = "species", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("sizes")
    public List<@Valid SizeEntity> sizes = new ArrayList<>();

    @OneToMany(mappedBy = "species", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("varieties")
    public List<@Valid VarietyEntity> varieties = new ArrayList<>();

    @OneToMany(mappedBy = "species", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("coats")
    public List<@Valid CoatEntity> coats = new ArrayList<>();
}
