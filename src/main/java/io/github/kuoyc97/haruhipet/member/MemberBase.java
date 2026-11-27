package io.github.kuoyc97.haruhipet.member;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.VersionedEntity;
import io.github.kuoyc97.haruhipet.core.graphql.Filterable;
import io.github.kuoyc97.haruhipet.core.graphql.Keyword;
import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * member 表的欄位對應，MemberEntity（REST 存取）與 MemberQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable 為
 * GraphQL 列表的白名單，只對 MemberQry 生效。
 */
@MappedSuperclass
public abstract class MemberBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "會員姓名為必填")
    @Size(max = 20, message = "會員姓名不可超過 20 個字")
    @Column(name = "name")
    public String name;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "行動電話為必填")
    @Size(max = 10, message = "行動電話不可超過 10 個字")
    @Column(name = "mobilephone")
    public String mobilePhone;

    @Keyword
    @Filterable
    @Size(max = 10, message = "市話不可超過 10 個字")
    @Column(name = "phone")
    public String phone;

    @Pattern(regexp = "^$|^.{10}$", message = "身分證字數不正確")
    @Column(name = "identityno")
    public String identityNo;

    @Size(max = 300, message = "地址不可超過 300 個字")
    @Column(name = "address")
    public String address;

    @Size(max = 200, message = "備註不可超過 200 個字")
    @Column(name = "rmk")
    public String rmk;

    @Keyword
    @Filterable
    @Sortable
    @Column(name = "memberid")
    public String memberId;

    @Column(name = "birthday")
    public LocalDate birthday;

    @Filterable
    @Sortable
    @NotNull(message = "會員狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
