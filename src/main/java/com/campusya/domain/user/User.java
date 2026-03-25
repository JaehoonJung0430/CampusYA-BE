package com.campusya.domain.user;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.enums.AuthProvider;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_provider_provider_id", columnNames = {"provider", "provider_id"})
})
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

    // 기존 로그인 수단 겸 인증 이메일입니다. 
    // 소셜 로그인 유저도 가입 과정에서 학교 이메일 인증을 거치므로 동일하게 저장됩니다.
    @Column(nullable = false, unique = true)
    private String email;

    // 소셜 로그인 유저는 비밀번호가 없으므로 nullable 허용으로 변경합니다.
    @Column
    private String password;

    // 로그인 제공자 (LOCAL, KAKAO, GOOGLE, APPLE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider;

    // 소셜 로그인 시 벤더사(구글/카카오)에서 부여하는 고유 식별자 ID
    // 로컬 가입자(LOCAL)인 경우 null로 저장됩니다.
    @Column(name = "provider_id")
    private String providerId;

    @Column(nullable = false, unique = true)
    private String nickname;
    
    private String profileImageUrl;

    // 유저의 가장 최근 학생증 이미지 경로 (Private R2 Key) 저장용
    @Column(name = "student_id_image_url")
    private String studentIdImageUrl;

    @Column 
    private Integer entranceYear;

    @Column 
    private Integer grade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserType userType;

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
                Role role, Long currentCharacterId, AuthProvider provider, String providerId) {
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
        
        this.provider = (provider != null) ? provider : AuthProvider.LOCAL;
        this.providerId = providerId;
    }

    public void update(String nickname, UserType userType, Integer entranceYear, Integer grade, EnrollmentStatus enrollmentStatus) {
        this.nickname = nickname;
        this.userType = userType;
        this.entranceYear = entranceYear;
        this.grade = grade;
        this.enrollmentStatus = enrollmentStatus;
    }

    public void withdraw() {
        this.accountStatus = AccountStatus.WITHDRAWN;
        this.nickname = "탈퇴한사용자_" + UUID.randomUUID().toString().substring(0, 8);
        this.profileImageUrl = DEFAULT_PROFILE_IMAGE_URL;
        this.deletedAt = LocalDateTime.now();
    }

    public void reRegister(String nickname, String password, UserType userType, Integer entranceYear, 
                           Integer grade, EnrollmentStatus enrollmentStatus, AuthProvider provider, String providerId) {
        this.nickname = nickname;
        this.password = password;
        this.userType = userType;
        this.entranceYear = entranceYear;
        this.grade = grade;
        this.enrollmentStatus = enrollmentStatus;
        this.accountStatus = AccountStatus.ACTIVE;
        this.dailyTokenLimit = DEFAULT_DAILY_TOKEN_LIMIT;
        
        this.provider = (provider != null) ? provider : AuthProvider.LOCAL;
        this.providerId = providerId;
    }

    public void updateProfileImage(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    // 💡 [신규] 학생증 이미지 경로를 갱신하는 비즈니스 로직
    public void updateStudentIdImage(String studentIdImageUrl) {
        this.studentIdImageUrl = studentIdImageUrl;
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