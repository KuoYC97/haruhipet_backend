package com.example.haruhi.basicsvc;

import com.example.haruhi.basicsvc.quote.BasicsvcPriceEntity;
import com.example.haruhi.pet.quote.SpeciesDependEntity;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;

/** 基本服務的 REST 存取（載入、存檔、停用）。欄位見 BasicsvcBase。 */
@Entity
@Table(name = "basicsvc")
public class BasicsvcEntity extends BasicsvcBase {

    @OneToMany(mappedBy = "basicsvc", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("prices")
    public List<@Valid BasicsvcPriceEntity> prices = new ArrayList<>();

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
