package com.example.haruhi.member;

import com.example.haruhi.member.quote.MemberEmrEntity;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import java.util.List;

/** 會員的 REST 存取（載入、存檔、停用）。欄位見 MemberBase。 */
@Entity
@Table(name = "member")
public class MemberEntity extends MemberBase {

    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    public List<@Valid MemberEmrEntity> emrs;
}
