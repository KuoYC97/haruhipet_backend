package io.github.kuoyc97.haruhipet.pet.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "species_variety")
public class VarietyDependEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "pk")
    public String pk;

    @Column(name = "name")
    public String name;

    /** 品種加費，null 代表不加費；訂單新增基本服務時據此自動加一筆品種加費。 */
    @Column(name = "fee")
    public BigDecimal fee;
}
