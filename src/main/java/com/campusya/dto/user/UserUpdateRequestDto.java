package com.campusya.dto.user;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import com.campusya.dto.auth.DepartmentInfo;
import lombok.Builder;

import java.util.List;

@Builder
public record UserUpdateRequestDto(
        String nickname,
        UserType userType,
        Integer grade,
        EnrollmentStatus enrollmentStatus,
        List<DepartmentInfo> departments
) {
}