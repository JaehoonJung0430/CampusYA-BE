package com.campusya.repository.term;

import com.campusya.domain.term.UserTermAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserTermAgreementRepository extends JpaRepository<UserTermAgreement, Long> {
    // 특정 유저의 동의 이력을 지우거나 조회할 때 추가 메서드 작성 가능
}