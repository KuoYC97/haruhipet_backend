package io.github.kuoyc97.haruhipet.code.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.code.CodeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 代碼明細，跟著所屬類別（CodeEntity）一起存檔。欄位見 CodeItemBase。 */
@Entity
@Table(name = "code_item")
public class ItemEntity extends CodeItemBase {

    @ManyToOne
    @JoinColumn(name = "codeuid")
    @JsonBackReference
    public CodeEntity code;
}
