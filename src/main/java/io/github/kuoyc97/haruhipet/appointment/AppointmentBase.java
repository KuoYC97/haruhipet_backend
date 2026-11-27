package io.github.kuoyc97.haruhipet.appointment;

import com.fasterxml.jackson.annotation.JsonFormat;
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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * appointment 表的欄位對應，AppointmentEntity（REST 存取）與 AppointmentQry（GraphQL 列表）共用。@Filterable／@Sortable
 * 為 GraphQL 列表的白名單，只對 AppointmentQry 生效。
 */
@MappedSuperclass
public abstract class AppointmentBase extends VersionedEntity {

    @Filterable
    @Sortable
    @Column(name = "appointmentid")
    public String appointmentId;

    @Filterable
    @Column(name = "petuid")
    public String petUid;

    @Filterable
    @Sortable
    @NotNull(message = "預約日期為必填")
    @Column(name = "apptdate")
    public LocalDate apptDate;

    @Sortable
    @NotNull(message = "預約時間為必填")
    @JsonFormat(pattern = "HH:mm")
    @Column(name = "appttime")
    public LocalTime apptTime;

    @Filterable
    @Sortable
    @NotNull(message = "服務地點為必填")
    @Pattern(regexp = "[SH]", message = "服務地點的值不正確")
    @Column(name = "svcplace")
    public String svcPlace;

    @Size(max = 300, message = "到府地址不可超過 300 個字")
    @Column(name = "address")
    public String address;

    @Digits(integer = 10, fraction = 1, message = "到府距離最多 1 位小數")
    @DecimalMin(value = "0", message = "到府距離須介於 0～9999.9")
    @DecimalMax(value = "9999.9", message = "到府距離須介於 0～9999.9")
    @Column(name = "km")
    public BigDecimal km;

    @Filterable
    @Sortable
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public AppointmentStatus status;

    @Sortable
    @Min(value = 1, message = "預估服務時間須介於 1～999 分鐘")
    @Max(value = 999, message = "預估服務時間須介於 1～999 分鐘")
    @Column(name = "estmin")
    public Integer estMin;

    @Size(max = 200, message = "備註不可超過 200 個字")
    @Column(name = "rmk")
    public String rmk;
}
