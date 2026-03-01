// src/main/java/com/campusya/domain/user/User.java
package com.campusya.domain.user;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.enums.UserType;
import com.campusya.dto.auth.AdditionalInfoRequestDto;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.campusya.dto.user.UserUpdateRequestDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.Column;
import java.util.UUID;

@Entity
@Getter
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    public static final String DEFAULT_PROFILE_IMAGE_URL = "https://pub-9a60f1a4a9804c9d800f9d7903db87de.r2.dev/profile/default_profile.png";
    private static final int DEFAULT_DAILY_TOKEN_LIMIT = 50000;
    private Long currentCharacterId;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UserDepartment> departments = new ArrayList<>();

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String nickname;
    
    private String profileImageUrl;

    // 
    // 👈 [수정] (nullable = false) 제거 (DB와 일치)
    @Column 
    private Integer entranceYear;

    // 
    // 👈 [수정] (nullable = false) 제거 (DB와 일치)
    @Column 
    private Integer grade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserType userType;

    // 
    // 👈 [수정] (nullable = false) 제거 (DB와 일치)
    @Enumerated(EnumType.STRING)
    @Column 
    private EnrollmentStatus enrollmentStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus accountStatus;

    private Integer reportCount = 0;
    private Integer penaltyPoint = 0;
    private LocalDateTime suspendedUntil;
    private LocalDateTime deletedAt;
    private Integer dailyTokenLimit;

    // -------------------------------------------------------
    // 학업 성취도 요약 (캐싱용 컬럼)
    // -------------------------------------------------------
    @Column(columnDefinition = "DOUBLE PRECISION DEFAULT 0.0")
    private Double totalGpa = 0.0;

    @Column(columnDefinition = "DOUBLE PRECISION DEFAULT 0.0")
    private Double majorGpa = 0.0;

    @Column(columnDefinition = "INTEGER DEFAULT 0")
    private Integer totalCredits = 0;

    @Column(columnDefinition = "INTEGER DEFAULT 0")
    private Integer majorCredits = 0;

    // 졸업을 위한 요구 총 이수학점 (기본값 132)
    @Column(nullable = false, columnDefinition = "INTEGER DEFAULT 132")
    private Integer requiredTotalCredits = 132;

    // 졸업을 위한 요구 전공 이수학점 (기본값 50)
    @Column(nullable = false, columnDefinition = "INTEGER DEFAULT 50")
    private Integer requiredMajorCredits = 50;

    @Builder
    public User(Campus campus, String email, String password, String nickname, String profileImageUrl,
                Integer entranceYear, Integer grade, UserType userType, EnrollmentStatus enrollmentStatus, 
                Role role, Long currentCharacterId) {
        this.campus = campus;
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.profileImageUrl = (profileImageUrl != null) ? profileImageUrl : DEFAULT_PROFILE_IMAGE_URL;
        this.entranceYear = entranceYear;
        this.grade = grade;
        this.userType = userType;
        this.enrollmentStatus = enrollmentStatus;
        this.role = (role != null) ? role : Role.USER;
        this.accountStatus = AccountStatus.ACTIVE;
        this.dailyTokenLimit = DEFAULT_DAILY_TOKEN_LIMIT;
        this.currentCharacterId = currentCharacterId;
        this.requiredTotalCredits = 132;
        this.requiredMajorCredits = 50;
    }
    /**
     * [수정] 서비스 레이어에서 '최종' 검증된 값으로만 유저 정보를 업데이트합니다.
     * 이 메서드는 더 이상 'if (dto.field() != null)' 체크를 하지 않습니다.
     * 서비스 레이어에서 null로 검증했다면, null로 덮어씁니다.
     */
    public void update(String nickname, UserType userType, Integer entranceYear, Integer grade, EnrollmentStatus enrollmentStatus) {
        this.nickname = nickname;
        this.userType = userType;
        this.entranceYear = entranceYear;
        this.grade = grade;
        this.enrollmentStatus = enrollmentStatus;
    }

    public void withdraw() {
        this.accountStatus = AccountStatus.WITHDRAWN;
        
        // 닉네임 Unique 제약조건 충돌 방지를 위해 무작위 난수 8자리 부여
        // 예: 탈퇴한사용자_a1b2c3d4
        this.nickname = "탈퇴한사용자_" + UUID.randomUUID().toString().substring(0, 8);
        
        this.profileImageUrl = DEFAULT_PROFILE_IMAGE_URL;
        this.deletedAt = LocalDateTime.now();
    }

    /**
     * [수정] reRegister 메서드도 서비스 레이어에서 검증된 null 값을 받을 수 있도록 수정합니다.
     * (AuthServiceImpl의 'completeRegistration'에서 이 로직을 사용)
     */
    public void reRegister(String nickname, String password, UserType userType, Integer entranceYear, Integer grade, EnrollmentStatus enrollmentStatus) {
        this.nickname = nickname;
        this.password = password;
        this.userType = userType;
        this.entranceYear = entranceYear;
        this.grade = grade;
        this.enrollmentStatus = enrollmentStatus;
        this.accountStatus = AccountStatus.ACTIVE;
        this.dailyTokenLimit = DEFAULT_DAILY_TOKEN_LIMIT;
    }

    public void updateProfileImage(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public void updatePassword(String newEncodedPassword) {
        this.password = newEncodedPassword;
    }

    public void updateCurrentCharacter(Long characterId) {
        this.currentCharacterId = characterId;
    }

    /**
     * 사용자의 졸업 요구 학점을 수정합니다.
     * 엔티티 내부에 비즈니스 로직을 두어 객체 지향적으로 상태를 변경합니다.
     */
    public void updateGraduationRequirements(Integer requiredTotalCredits, Integer requiredMajorCredits) {
        this.requiredTotalCredits = requiredTotalCredits;
        this.requiredMajorCredits = requiredMajorCredits;
    }

    /**
     * 학업 통계 업데이트
     * AcademicsService에서 성적 변동 시 호출
     */
    public void updateAcademicStats(Double totalGpa, Double majorGpa, Integer totalCredits, Integer majorCredits) {
        this.totalGpa = totalGpa;
        this.majorGpa = majorGpa;
        this.totalCredits = totalCredits;
        this.majorCredits = majorCredits;
    }
}