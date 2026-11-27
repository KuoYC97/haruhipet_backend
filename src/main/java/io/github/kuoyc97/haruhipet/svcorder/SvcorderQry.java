package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import io.github.kuoyc97.haruhipet.pet.quote.MemberDependEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.AppointmentDependEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** 服務訂單的 GraphQL 列表（唯讀），由 ListQuerySvc 查詢，關聯以 LEFT JOIN FETCH 一次取齊。欄位見 SvcorderBase。 */
@Entity
@Immutable
@Table(name = "svcorder")
public class SvcorderQry extends SvcorderBase {

    @Sortable("appointmentId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointmentuid", insertable = false, updatable = false)
    public AppointmentDependEntity appointment;

    @Sortable("name")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "petuid", insertable = false, updatable = false)
    public PetQry pet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "memberuid", insertable = false, updatable = false)
    public MemberDependEntity member;
}
