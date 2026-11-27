package io.github.kuoyc97.haruhipet.svcorder;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.quote.MemberDependEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.AppointmentDependEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderItemEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderStyleEntity;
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

@Entity
@Table(name = "svcorder")
public class SvcorderEntity extends SvcorderBase {

    @OneToMany(mappedBy = "svcorder", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("items")
    public List<@Valid SvcorderItemEntity> items = new ArrayList<>();

    @OneToMany(mappedBy = "svcorder", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("styles")
    public List<SvcorderStyleEntity> styles = new ArrayList<>();

    /** 唯讀：來源預約、毛孩（含物種、品種）、飼主；存檔以各 uid 欄位為準。 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "appointmentuid", insertable = false, updatable = false)
    public AppointmentDependEntity appointment;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "petuid", insertable = false, updatable = false)
    public PetEntity pet;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "memberuid", insertable = false, updatable = false)
    public MemberDependEntity member;
}
