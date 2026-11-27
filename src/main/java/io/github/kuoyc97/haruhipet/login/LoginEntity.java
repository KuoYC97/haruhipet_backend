package io.github.kuoyc97.haruhipet.login;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** admin 表的唯讀對應，供登入與 token 驗證；寫入走 AdminEntity。 */
@Entity
@Immutable
@Table(name = "admin")
public class LoginEntity {
    @Id
    @Column(name = "pk")
    @JsonIgnore
    public String pk;

    @Column(name = "account")
    public String account;

    @Column(name = "password")
    public String pwd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;

    @Column(name = "name")
    public String name;
}
