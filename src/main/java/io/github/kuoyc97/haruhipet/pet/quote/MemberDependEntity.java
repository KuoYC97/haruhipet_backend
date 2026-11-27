package io.github.kuoyc97.haruhipet.pet.quote;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "member")
public class MemberDependEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "pk")
    public String pk;

    @Column(name = "memberid")
    public String memberId;

    @Column(name = "name")
    public String name;
}
