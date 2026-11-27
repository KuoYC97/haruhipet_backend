package io.github.kuoyc97.haruhipet.basicsvc.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Entity
@Table(name = "basicsvc_price")
public class BasicsvcPriceEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "basicsvcuid")
    @JsonBackReference("prices")
    public BasicsvcEntity basicsvc;

    @NotBlank(message = "毛質類型為必填")
    @Column(name = "coattypeuid")
    public String coattypeUid;

    @NotNull(message = "體重下限為必填")
    @Digits(integer = 10, fraction = 1, message = "體重下限最多 1 位小數")
    @DecimalMin(value = "0", message = "體重下限須介於 0～9999.9")
    @DecimalMax(value = "9999.9", message = "體重下限須介於 0～9999.9")
    @Column(name = "weightmin")
    public BigDecimal weightMin;

    @NotNull(message = "體重上限為必填")
    @Digits(integer = 10, fraction = 1, message = "體重上限最多 1 位小數")
    @DecimalMin(value = "0", message = "體重上限須介於 0～9999.9")
    @DecimalMax(value = "9999.9", message = "體重上限須介於 0～9999.9")
    @Column(name = "weightmax")
    public BigDecimal weightMax;

    @NotNull(message = "建議底價為必填")
    @Digits(integer = 10, fraction = 2, message = "建議底價最多 2 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "建議底價須大於 0 且不超過 99999999.99")
    @DecimalMax(value = "99999999.99", message = "建議底價須大於 0 且不超過 99999999.99")
    @Column(name = "price")
    public BigDecimal price;
}
