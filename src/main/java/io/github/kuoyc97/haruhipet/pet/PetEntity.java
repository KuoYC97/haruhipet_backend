package io.github.kuoyc97.haruhipet.pet;

import io.github.kuoyc97.haruhipet.pet.quote.MemberDependEntity;
import io.github.kuoyc97.haruhipet.pet.quote.SpeciesDependEntity;
import io.github.kuoyc97.haruhipet.pet.quote.VarietyDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/** 毛孩的 REST 存取（載入、存檔、停用）。欄位見 PetBase。 */
@Entity
@Table(name = "pet")
public class PetEntity extends PetBase {

    /** 僅 /pet/quickcreate 回傳：true 代表手機已有會員，毛孩建在既有會員名下。不存 DB。 */
    @Transient public Boolean existingMember;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "memberuid", insertable = false, updatable = false) // 設為唯讀
    public MemberDependEntity member;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "speciesuid", insertable = false, updatable = false)
    public SpeciesDependEntity species;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "varietyuid", insertable = false, updatable = false)
    public VarietyDependEntity variety;
}
