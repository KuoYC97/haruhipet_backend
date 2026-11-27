package io.github.kuoyc97.haruhipet.appointment;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemEntity;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/** 預約的 REST 存取（載入、存檔、狀態）。欄位見 AppointmentBase。 */
@Entity
@Table(name = "appointment")
public class AppointmentEntity extends AppointmentBase {

    @OneToMany(mappedBy = "appointment", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference("items")
    public List<AppointmentItemEntity> items = new ArrayList<>();

    /** 唯讀：毛孩（含飼主、物種），存檔以 petUid 為準。 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "petuid", insertable = false, updatable = false)
    public PetEntity pet;
}
