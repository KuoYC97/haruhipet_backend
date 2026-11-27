package io.github.kuoyc97.haruhipet.extrasvc.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

@Entity
@Table(name = "extrasvc_price")
public class ExtrasvcPriceEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "extrasvcuid")
    @JsonBackReference("prices")
    public ExtrasvcEntity extrasvc;

    @Column(name = "sizeuid")
    public String sizeUid;

    @Column(name = "coattypeuid")
    public String coattypeUid;

    /** 空字串由 ExtrasvcSvc 存檔前轉為 null（固定價）。 */
    @Pattern(regexp = "|MINUTE|HOUR|PART", message = "計價單位只允許 MINUTE、HOUR、PART")
    @Column(name = "unit")
    public String unit;

    @Digits(integer = 10, fraction = 1, message = "單位量最多 1 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "單位量須大於 0 且不超過 9999.9")
    @DecimalMax(value = "9999.9", message = "單位量須大於 0 且不超過 9999.9")
    @Column(name = "unitqty")
    public BigDecimal unitQty;

    @NotNull(message = "建議底價為必填")
    @Digits(integer = 10, fraction = 2, message = "建議底價最多 2 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "建議底價須大於 0 且不超過 99999999.99")
    @DecimalMax(value = "99999999.99", message = "建議底價須大於 0 且不超過 99999999.99")
    @Column(name = "price")
    public BigDecimal price;
}
