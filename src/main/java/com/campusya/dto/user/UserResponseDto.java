package com.campusya.dto.user;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import lombok.Builder;

import java.util.List;

@Builder
public record UserResponseDto(
        String nickname,
        String email,
        String profileImageUrl,
        String schoolName,
        String campusName,
        String homeCharacterImageUrl,
        String aiCharacterImageUrl,
        String aiCharacterName,
        UserType userType,
        Integer entranceYear,
        Integer grade,
        EnrollmentStatus enrollmentStatus,
        List<UserDepartmentResponseDto> departments
) {
    // UserService에서 직접 빌더를 사용하여 DTO를 생성하므로,
    // 이 정적 메소드는 더 이상 필요하지 않습니다.
}