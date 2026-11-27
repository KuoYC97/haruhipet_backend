package io.github.kuoyc97.haruhipet.idnum;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "idnum")
public class IdNumEntity {
    @Id
    @Column(name = "pk")
    @JsonIgnore
    public String pk;

    @Column(name = "type")
    public String type;

    @Column(name = "curnum")
    public Integer curnum;

    @UpdateTimestamp
    @Column(name = "updatetime")
    @JsonIgnore
    private LocalDateTime updatetime;
}
