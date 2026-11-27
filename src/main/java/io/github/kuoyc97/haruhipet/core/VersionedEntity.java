package io.github.kuoyc97.haruhipet.core;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;

@MappedSuperclass
public abstract class VersionedEntity extends BaseEntity {

    @Version
    @Column(name = "ver", nullable = false)
    private Integer ver;

    public Integer getVer() {
        return ver;
    }

    /**
     * 樂觀鎖版號必須可被 Jackson 寫入：前端載入時取得、存檔時原樣送回， Spring Data 的 isNew() 靠它區分新增（null）與更新（有值）。
     * 寫不進去就會誤判成新增而呼叫 persist()，對已存在的 pk 丟 PropertyValueException。業務程式碼不應呼叫這個 setter。
     */
    public void setVer(Integer ver) {
        this.ver = ver;
    }
}
