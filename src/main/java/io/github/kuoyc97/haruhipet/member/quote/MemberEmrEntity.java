package io.github.kuoyc97.haruhipet.member.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.member.MemberEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "member_emr")
public class MemberEmrEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "memberuid")
    @JsonBackReference
    public MemberEntity member;

    @NotBlank(message = "緊急聯絡人姓名為必填")
    @Size(max = 20, message = "緊急聯絡人姓名不可超過 20 個字")
    @Column(name = "name")
    public String name;

    @NotBlank(message = "緊急聯絡人手機為必填")
    @Size(max = 10, message = "緊急聯絡人手機不可超過 10 個字")
    @Column(name = "mobilephone")
    public String mobilePhone;
}
