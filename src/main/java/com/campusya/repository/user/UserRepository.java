// src/main/java/com/campusya/repository/user/UserRepository.java
package com.campusya.repository.user;

import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List; // 👈 [추가]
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
    // (이 메서드는 현재 AuthServiceImpl에서 사용하지 않지만, 다른 곳에서 쓸 수 있으니 남겨둡니다.)
    boolean existsByEmailStartsWithAndAccountStatusIsNot(String prefix, AccountStatus accountStatus);

    /**
     * [수정] 특정 학교(School) 내에서, 동일한 이메일 아이디(local-part)로
     * 시작하는 모든 계정(활성, 탈퇴 포함)을 조회합니다.
     *
     * @param schoolId : 확인할 학교의 ID
     * @param emailPrefix : 확인할 이메일 아이디 (예: "c311158@%")
     * @return : User 리스트
     */
    @Query("SELECT u FROM User u " +
           "JOIN u.campus c " +
           "WHERE c.school.id = :schoolId " +
           "AND u.email LIKE :emailPrefix")
    List<User> findAllBySchoolIdAndEmailPrefix(
            @Param("schoolId") Long schoolId,
            @Param("emailPrefix") String emailPrefix
    );
}