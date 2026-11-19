package com.example.haruhi.svcorder.quote;

import com.example.haruhi.core.BaseEntity;
import com.example.haruhi.svcorder.SvcorderEntity;
import com.fasterxml.jackson.annotation.JsonBackReference;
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
