package com.campusya.repository.user;

import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    /**
     * [추가] 특정 학교(School) 내에서, 특정 이메일을 '제외'하고,
     * 동일한 이메일 아이디(local-part)로 시작하는 '활성' 계정이 있는지 확인합니다.
     *
     * @param schoolId : 확인할 학교의 ID
     * @param emailPrefix : 확인할 이메일 아이디 (예: "c311158@%")
     * @param excludedEmail : 검사에서 제외할 특정 이메일 (예: "c311158@g.hongik.ac.kr")
     * @return : 존재하면 true
     */
    @Query("SELECT COUNT(u) > 0 FROM User u " +
           "JOIN u.campus c " +
           "WHERE c.school.id = :schoolId " +
           "AND u.email LIKE :emailPrefix " +
           "AND u.email != :excludedEmail " +
           "AND u.accountStatus != com.campusya.domain.enums.AccountStatus.WITHDRAWN")
    boolean existsBySchoolIdAndEmailPrefixExcludingEmail(
            @Param("schoolId") Long schoolId,
            @Param("emailPrefix") String emailPrefix,
            @Param("excludedEmail") String excludedEmail
    );
}