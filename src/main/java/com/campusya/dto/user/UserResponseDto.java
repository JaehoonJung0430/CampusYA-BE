package com.campusya.dto.user;

import com.campusya.domain.user.User;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import lombok.Builder;

import java.util.List;
import java.util.stream.Collectors;

@Builder
public record UserResponseDto(
        String nickname,
        String email,
        String profileImageUrl,
        String schoolName,
        String campusName,
        UserType userType,
        Integer entranceYear,
        EnrollmentStatus enrollmentStatus,
        List<UserDepartmentResponseDto> departments
) {
    public static UserResponseDto from(User user) {
        return UserResponseDto.builder()
                .nickname(user.getNickname())
                .email(user.getEmail())
                .profileImageUrl(user.getProfileImageUrl())
                .schoolName(user.getCampus().getSchool().getName())
                .campusName(user.getCampus().getName())
                .userType(user.getUserType())
                .entranceYear(user.getEntranceYear())
                .enrollmentStatus(user.getEnrollmentStatus())
                .departments(user.getDepartments().stream()
                        .map(UserDepartmentResponseDto::from)
                        .collect(Collectors.toList()))
                .build();
    }
}