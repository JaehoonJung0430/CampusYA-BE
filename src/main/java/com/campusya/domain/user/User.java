package com.campusya.domain.user;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.dto.auth.AdditionalInfoRequestDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;

/**
 * 서비스의 사용자 정보를 나타내는 핵심 엔티티입니다.
 * 'user'는 데이터베이스 예약어일 수 있으므로 테이블명을 'users'로 지정합니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users")
public class User extends BaseEntity {

    public static final String DEFAULT_PROFILE_IMAGE_URL = "https://your-server.com/default_profile.png";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    // 사용자의 학과 목록입니다. cascade와 orphanRemoval 설정을 통해 User 엔티티의 생명주기에 종속되도록 합니다.
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UserDepartment> departments = new ArrayList<>();

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String nickname;

    private String profileImageUrl;

    @Column(nullable = false)
    private Integer entranceYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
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

    @Builder
    public User(Campus campus, String email, String password, String nickname, String profileImageUrl, // 👈 빌더에 추가
                Integer entranceYear, UserType userType, EnrollmentStatus enrollmentStatus, Role role) {
        this.campus = campus;
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.profileImageUrl = (profileImageUrl != null) ? profileImageUrl : DEFAULT_PROFILE_IMAGE_URL; // 👈 기본값 설정
        this.entranceYear = entranceYear;
        this.userType = userType;
        this.enrollmentStatus = enrollmentStatus;
        this.role = (role != null) ? role : Role.USER;
        this.accountStatus = AccountStatus.ACTIVE;
    }

    public void update(UserUpdateRequestDto dto) {
        if (dto.nickname() != null) {
            this.nickname = dto.nickname();
        }
        if (dto.userType() != null) {
            this.userType = dto.userType();
        }
        if (dto.enrollmentStatus() != null) {
            this.enrollmentStatus = dto.enrollmentStatus();
        }
    }

    public void withdraw() {
        this.accountStatus = AccountStatus.WITHDRAWN;
        this.nickname = "탈퇴한 사용자"; // 닉네임 익명화
        this.profileImageUrl = DEFAULT_PROFILE_IMAGE_URL; // 프로필 이미지 기본값으로 변경
        this.deletedAt = LocalDateTime.now();
        // 필요하다면 email, password 등 다른 개인정보도 null이나 빈 값으로 초기화할 수 있습니다.
    }

    public void reRegister(String nickname, String password, AdditionalInfoRequestDto dto) {
        this.nickname = nickname;
        this.password = password;
        this.userType = dto.userType();
        this.entranceYear = dto.entranceYear();
        this.enrollmentStatus = dto.enrollmentStatus();
        this.accountStatus = AccountStatus.ACTIVE; // 계정 상태를 다시 '활성'으로 변경
        // profileImageUrl은 기본값으로 다시 설정하거나 유지할 수 있음
    }
}