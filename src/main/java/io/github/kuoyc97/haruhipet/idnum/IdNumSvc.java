package io.github.kuoyc97.haruhipet.idnum;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdNumSvc {
    private final IdNumRepository repository;

    public IdNumSvc(IdNumRepository repository) {
        this.repository = repository;
    }

    /** 取下一個流水號：鎖定該 type 的列後加 1 再回傳。type 沒有種子資料是設定錯誤，明確拋出而非 NullPointerException。 */
    @Transactional
    public Integer getNumAndUpdate(String type) {
        IdNumEntity entity = repository.getNumEntity(type);
        if (entity == null) {
            throw new IllegalStateException("idnum 缺少編號類別 " + type + " 的種子資料");
        }
        entity.curnum += 1;
        repository.saveAndFlush(entity);

        return entity.curnum;
    }
}
