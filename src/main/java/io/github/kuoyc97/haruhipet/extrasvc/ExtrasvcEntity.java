package io.github.kuoyc97.haruhipet.extrasvc;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.pet.quote.SpeciesDependEntity;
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

/** 加價服務的 REST 存取（載入、存檔、停用）。欄位見 ExtrasvcBase。 */
@Entity
@Table(name = "extrasvc")
public class ExtrasvcEntity extends ExtrasvcBase {

    @OneToMany(mappedBy = "extrasvc", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("prices")
    public List<@Valid ExtrasvcPriceEntity> prices = new ArrayList<>();

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
