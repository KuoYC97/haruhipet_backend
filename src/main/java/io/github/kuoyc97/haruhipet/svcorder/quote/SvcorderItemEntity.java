package io.github.kuoyc97.haruhipet.svcorder.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.appointment.quote.BasicsvcDependEntity;
import io.github.kuoyc97.haruhipet.appointment.quote.ExtrasvcDependEntity;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Entity
@Table(name = "svcorder_item")
public class SvcorderItemEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "svcorderuid")
    @JsonBackReference("items")
    public SvcorderEntity svcorder;

    /** 唯讀：所選服務，存檔以 basicsvcUid／extrasvcUid 為準；顯示名稱用快照 svcName。 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "basicsvcuid", insertable = false, updatable = false)
    public BasicsvcDependEntity basicsvc;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "extrasvcuid", insertable = false, updatable = false)
    public ExtrasvcDependEntity extrasvc;

    @Column(name = "itemtype")
    public String itemType;

    @Column(name = "basicsvcuid")
    public String basicsvcUid;

    @Column(name = "extrasvcuid")
    public String extrasvcUid;

    @Column(name = "varietyuid")
    public String varietyUid;

    @Column(name = "homevisituid")
    public String homevisitUid;

    /** 臨時費用（ADHOC）必填由 SvcorderSvc 檢查；其餘類型由後端快照。 */
    @Size(max = 100, message = "名稱不可超過 100 個字")
    @Column(name = "svcname")
    public String svcName;

    @Digits(integer = 10, fraction = 2, message = "單價最多 2 位小數")
    @DecimalMin(value = "0", message = "單價須介於 0～99999999.99")
    @DecimalMax(value = "99999999.99", message = "單價須介於 0～99999999.99")
    @Column(name = "price")
    public BigDecimal price;

    @NotNull(message = "數量為必填")
    @Digits(integer = 10, fraction = 1, message = "數量最多 1 位小數")
    @DecimalMin(value = "0", inclusive = false, message = "數量須大於 0 且不超過 9999.9")
    @DecimalMax(value = "9999.9", message = "數量須大於 0 且不超過 9999.9")
    @Column(name = "qty")
    public BigDecimal qty;

    /** 快照：加價服務命中級距的計價單位（MINUTE／HOUR／PART），固定價與非 EXTRA 為 null；由後端寫入。 */
    @Column(name = "unit")
    public String unit;

    /** 快照：一單位的量，如「每 10 分鐘」為 10；與 unit 同為 null 或同不為 null。 */
    @Column(name = "unitqty")
    public BigDecimal unitQty;
}
