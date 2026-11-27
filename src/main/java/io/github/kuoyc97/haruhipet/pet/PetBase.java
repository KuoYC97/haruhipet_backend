package io.github.kuoyc97.haruhipet.pet;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.VersionedEntity;
import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import io.github.kuoyc97.haruhipet.core.graphql.Keyword;
import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * pet 表的欄位對應，PetEntity（REST 存取）與 PetQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為 GraphQL
 * 列表的白名單，只對 PetQry 生效。
 */
@MappedSuperclass
public abstract class PetBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @Column(name = "petid")
    public String petId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "毛孩名稱為必填")
    @Size(max = 48, message = "毛孩名稱不可超過 48 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @Column(name = "memberuid")
    public String memberUid;

    @Filterable
    @NotBlank(message = "物種為必填")
    @Column(name = "speciesuid")
    public String speciesUid;

    @Filterable
    @Column(name = "varietyuid")
    public String varietyUid;

    @Column(name = "coattypeuid")
    public String coattypeUid;

    @Column(name = "sizeuid")
    public String sizeUid;

    @Column(name = "birthday")
    public LocalDate birthday;

    @Digits(integer = 10, fraction = 1, message = "體重最多 1 位小數")
    @DecimalMin(value = "0", message = "體重須介於 0～999.9")
    @DecimalMax(value = "999.9", message = "體重須介於 0～999.9")
    @Column(name = "kilogram")
    public BigDecimal kilogram;

    @Filterable
    @Sortable
    @NotNull(message = "性別為必填")
    @Pattern(regexp = "[MF]", message = "性別的值不正確")
    @Column(name = "sex")
    public String sex;

    @NotNull(message = "是否植入晶片為必填")
    @Pattern(regexp = "[YN]", message = "是否植入晶片的值不正確")
    @Column(name = "iswafer")
    public String isWafer;

    @Size(max = 15, message = "晶片號碼不可超過 15 個字")
    @Column(name = "microchipno")
    public String microchipNo;

    @NotNull(message = "是否單獨留置為必填")
    @Pattern(regexp = "[YN]", message = "是否單獨留置的值不正確")
    @Column(name = "isalone")
    public String isAlone;

    @NotNull(message = "是否結紮為必填")
    @Pattern(regexp = "[YN]", message = "是否結紮的值不正確")
    @Column(name = "isneutered")
    public String isNeutered;

    @Size(max = 200, message = "備註不可超過 200 個字")
    @Column(name = "rmk")
    public String rmk;

    @Filterable
    @Sortable
    @NotNull(message = "狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
