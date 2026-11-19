package com.example.haruhi.basicsvc;

import com.example.haruhi.core.ActiveStatus;
import com.example.haruhi.core.VersionedEntity;
import com.example.haruhi.core.graphql.Filterable;
import com.example.haruhi.core.graphql.Keyword;
import com.example.haruhi.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * basicsvc 表的欄位對應，BasicsvcEntity（REST 存取）與 BasicsvcQry（GraphQL 列表）共用。@Keyword／@Filterable／@Sortable
 * 為 GraphQL 列表的白名單，只對 BasicsvcQry 生效。
 */
@MappedSuperclass
public abstract class BasicsvcBase extends VersionedEntity {

    @Keyword
    @Filterable
    @Sortable
    @Column(name = "basicsvcid")
    public String basicsvcId;

    @Keyword
    @Filterable
    @Sortable
    @NotBlank(message = "服務名稱為必填")
    @Size(max = 100, message = "服務名稱不可超過 100 個字")
    @Column(name = "name")
    public String name;

    @Filterable
    @NotBlank(message = "適用種類為必填")
    @Column(name = "speciesuid")
    public String speciesUid;

    @Filterable
    @Sortable
    @NotNull(message = "狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
