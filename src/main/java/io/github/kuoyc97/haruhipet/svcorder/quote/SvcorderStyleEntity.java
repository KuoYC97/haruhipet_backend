package io.github.kuoyc97.haruhipet.svcorder.quote;

import com.fasterxml.jackson.annotation.JsonBackReference;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "svcorder_style")
public class SvcorderStyleEntity extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "svcorderuid")
    @JsonBackReference("styles")
    public SvcorderEntity svcorder;

    @Column(name = "styleitemuid")
    public String styleItemUid;
}
