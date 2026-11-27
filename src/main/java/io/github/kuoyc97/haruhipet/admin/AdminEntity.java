package io.github.kuoyc97.haruhipet.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 管理員的 REST 存取（載入、存檔、停用、刪除）。其餘欄位見 AdminBase。 */
@Entity
@Table(name = "admin")
public class AdminEntity extends AdminBase {

    /** 只接收不輸出：前端送來的是明文，存入前由 AdminSvc.save() 雜湊；回應與查詢結果都不含密碼。 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password")
    public String pwd;
}
