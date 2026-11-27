package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.core.VersionedEntity;
import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * svcorder 表的欄位對應，SvcorderEntity（REST 存取）與 SvcorderQry（GraphQL 列表）共用。@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 SvcorderQry 生效。
 */
@MappedSuperclass
public abstract class SvcorderBase extends VersionedEntity {

    @Sortable
    @Column(name = "svcorderid")
    public String svcorderId;

    @Column(name = "appointmentuid")
    public String appointmentUid;

    @Filterable
    @Column(name = "memberuid")
    public String memberUid;

    @Filterable
    @Column(name = "petuid")
    public String petUid;

    @Filterable
    @Sortable
    @Column(name = "orderdate")
    public LocalDate orderDate;

    @Column(name = "notifytime")
    public LocalDateTime notifyTime;

    @NotNull(message = "新客標記為必填")
    @Pattern(regexp = "[YN]", message = "新客標記的值不正確")
    @Column(name = "isnew")
    public String isNew;

    @Filterable
    @Sortable
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public SvcorderStatus status;

    @Sortable
    @Column(name = "totalamount")
    public BigDecimal totalAmount;

    /** null 由 SvcorderSvc 存檔前補 0。 */
    @Digits(integer = 10, fraction = 2, message = "折扣最多 2 位小數")
    @DecimalMin(value = "0", message = "折扣須介於 0～99999999.99")
    @DecimalMax(value = "99999999.99", message = "折扣須介於 0～99999999.99")
    @Column(name = "discount")
    public BigDecimal discount;

    @Column(name = "paymethod")
    public String payMethod;

    @Size(max = 200, message = "備註不可超過 200 個字")
    @Column(name = "rmk")
    public String rmk;
}
