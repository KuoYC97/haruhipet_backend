package io.github.kuoyc97.haruhipet.login;

import java.util.Optional;
import org.springframework.data.repository.Repository;

/** 登入與 token 驗證用，只讀不寫；admin 表的寫入一律走 AdminRepository（有樂觀鎖與欄位驗證）。 */
public interface LoginRepository extends Repository<LoginEntity, String> {

    Optional<LoginEntity> findById(String pk);

    LoginEntity findByAccount(String account);
}
