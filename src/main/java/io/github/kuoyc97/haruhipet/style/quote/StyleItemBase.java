package io.github.kuoyc97.haruhipet.style.quote;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** style_item 表的欄位對應，StyleItemEntity（隨部位存檔）與 StyleItemQry（GraphQL 唯讀）共用。 */
@MappedSuperclass
public abstract class StyleItemBase extends BaseEntity {

    @NotBlank(message = "選項名稱為必填")
    @Size(max = 24, message = "選項名稱不可超過 24 個字")
    @Column(name = "name")
    public String name;

    @NotNull(message = "選項排序為必填")
    @Column(name = "seq")
    public Integer seq;

    @NotNull(message = "選項狀態為必填")
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public ActiveStatus status;
}
