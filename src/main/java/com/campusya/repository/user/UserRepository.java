package com.campusya.repository.user;

import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.enums.AuthProvider;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 사용자를 찾는 메소드 (로그인 시 사용 - 기존 유지)
    Optional<User> findByEmail(String email);

    // [신규 추가] 비동기 처리 시 세션 끊김 방지를 위해 캠퍼스와 학교 정보를 한 번에 가져오는 메서드
    @Query("SELECT u FROM User u " +
           "JOIN FETCH u.campus c " +
           "JOIN FETCH c.school s " +
           "WHERE u.email = :email")
    Optional<User> findByEmailWithCampusAndSchool(@Param("email") String email);

    // 이메일 전체가 일치하는 데이터가 있는지 확인 (기존 유지)
    boolean existsByEmail(String email);

    // 닉네임이 일치하는 데이터가 있는지 확인 (기존 유지)
    boolean existsByNickname(String nickname);

    // 특정 이메일로 시작하고, 계정 상태가 '탈퇴'가 아닌 사용자가 있는지 확인 (기존 유지)
    boolean existsByEmailStartsWithAndAccountStatusIsNot(String prefix, AccountStatus accountStatus);

    /**
     * 특정 학교(School) 내에서, 동일한 이메일 아이디(local-part)로
     * 시작하는 모든 계정(활성, 탈퇴 포함)을 조회합니다.
     */
    @Query("SELECT u FROM User u " +
           "JOIN u.campus c " +
           "WHERE c.school.id = :schoolId " +
           "AND u.email LIKE :emailPrefix")
    List<User> findAllBySchoolIdAndEmailPrefix(
            @Param("schoolId") Long schoolId,
            @Param("emailPrefix") String emailPrefix
    );

    // 💡 [신규 추가] 소셜 제공자와 고유 식별자로 유저를 조회하는 쿼리 (소셜 로그인 판별 시 사용)
    Optional<User> findByProviderAndProviderId(AuthProvider provider, String providerId);
}