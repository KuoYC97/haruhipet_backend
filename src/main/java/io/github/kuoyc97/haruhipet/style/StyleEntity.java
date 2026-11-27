package io.github.kuoyc97.haruhipet.style;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import io.github.kuoyc97.haruhipet.pet.quote.SpeciesDependEntity;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;

/** 造型部位的 REST 存取（載入、存檔、停用）。欄位見 StyleBase。 */
@Entity
@Table(name = "style")
public class StyleEntity extends StyleBase {

    /** 依 seq、再依 name 排序（style.md：選項以 seq 排序） */
    @OneToMany(mappedBy = "style", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC, name ASC")
    @JsonManagedReference("items")
    public List<@Valid StyleItemEntity> items = new ArrayList<>();

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;
}
