package io.github.kuoyc97.haruhipet.code;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import io.github.kuoyc97.haruhipet.code.quote.ItemEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import java.util.List;

/** 共用代碼類別的 REST 存取（載入、存檔、停用）。欄位見 CodeBase。 */
@Entity
@Table(name = "code")
public class CodeEntity extends CodeBase {

    /** 依 seq、再依 name 排序（code.md C-4：seq 只在順序有意義的類別填，其餘留 0 由 name 排） */
    @OneToMany(mappedBy = "code", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC, name ASC")
    @JsonManagedReference
    public List<@Valid ItemEntity> items;
}
