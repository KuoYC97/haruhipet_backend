package io.github.kuoyc97.haruhipet.admin;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminRepository extends JpaRepository<AdminEntity, String> {

    /** 新增時檢查帳號是否已被使用；比對方式與登入（LoginRepository.findByAccount）一致，區分大小寫。 */
    boolean existsByAccount(String account);

    /** 編輯時檢查帳號是否被「其他」管理員使用（排除自己）。 */
    boolean existsByAccountAndPkNot(String account, String pk);

    /** 鎖住（SELECT ... FOR UPDATE）指定狀態的所有帳號；須在交易內呼叫，交易結束才釋放。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AdminEntity a where a.status = :status")
    List<AdminEntity> lockAllByStatus(@Param("status") ActiveStatus status);
}
