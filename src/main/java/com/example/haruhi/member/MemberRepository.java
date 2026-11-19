package com.example.haruhi.member;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<MemberEntity, String> {

    Optional<MemberEntity> findFirstByMobilePhoneOrderByMemberIdAsc(String mobilePhone);
}
