package com.campusya.repository.term;

import com.campusya.domain.term.Term;
import com.campusya.domain.term.UserTermAgreement;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserTermAgreementRepository extends JpaRepository<UserTermAgreement, Long> {
    
    // 특정 유저와 단일 약관 매핑 단건 조회 (토글 시 사용)
    Optional<UserTermAgreement> findByUserAndTerm(User user, Term term);
    
    // 특정 유저의 '모든' 약관 동의 이력 조회 (상태 조회 API 시 사용)
    List<UserTermAgreement> findAllByUser(User user);
}