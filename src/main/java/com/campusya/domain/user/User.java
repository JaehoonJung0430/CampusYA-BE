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

@Entity
@Getter
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    public static final String DEFAULT_PROFILE_IMAGE_URL = "https://campusya-storage.s3.ap-northeast-2.amazonaws.com/profile/default_profile.png";
    private static final int DEFAULT_DAILY_TOKEN_LIMIT = 50000;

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

    @Builder
    public User(Campus campus, String email, String password, String nickname, String profileImageUrl,
                Integer entranceYear, Integer grade, UserType userType, EnrollmentStatus enrollmentStatus, Role role) {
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
        if (dto.grade() != null) {
            this.grade = dto.grade();
        }
    }

    public void withdraw() {
        this.accountStatus = AccountStatus.WITHDRAWN;
        this.nickname = "탈퇴한 사용자";
        this.profileImageUrl = DEFAULT_PROFILE_IMAGE_URL;
        this.deletedAt = LocalDateTime.now();
    }

    public void reRegister(String nickname, String password, AdditionalInfoRequestDto dto) {
        this.nickname = nickname;
        this.password = password;
        this.userType = dto.userType();
        this.entranceYear = dto.entranceYear();
        this.grade = dto.grade();
        this.enrollmentStatus = dto.enrollmentStatus();
        this.accountStatus = AccountStatus.ACTIVE;
        this.dailyTokenLimit = DEFAULT_DAILY_TOKEN_LIMIT;
    }

    public void updateProfileImage(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public void updatePassword(String newEncodedPassword) {
        this.password = newEncodedPassword;
    }
}