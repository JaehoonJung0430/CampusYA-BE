package com.campusya.repository.user;

import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 사용자를 찾는 메소드 (로그인 시 사용)
    Optional<User> findByEmail(String email);

    // 이메일 전체가 일치하는 데이터가 있는지 확인 (회원가입 시 중복 확인)
    boolean existsByEmail(String email);

    // 닉네임이 일치하는 데이터가 있는지 확인 (회원가입 시 중복 확인)
    boolean existsByNickname(String nickname);

    // 특정 이메일로 시작하고, 계정 상태가 '탈퇴'가 아닌 사용자가 있는지 확인
    boolean existsByEmailStartsWithAndAccountStatusIsNot(String prefix, AccountStatus accountStatus);
}