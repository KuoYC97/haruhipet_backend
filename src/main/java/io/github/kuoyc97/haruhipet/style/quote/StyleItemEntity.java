package io.github.kuoyc97.haruhipet.style.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.style.StyleEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 造型選項，跟著所屬部位（StyleEntity）一起存檔。欄位見 StyleItemBase。 */
@Entity
@Table(name = "style_item")
public class StyleItemEntity extends StyleItemBase {

    @ManyToOne
    @JoinColumn(name = "styleuid")
    @JsonBackReference("items")
    public StyleEntity style;
}
