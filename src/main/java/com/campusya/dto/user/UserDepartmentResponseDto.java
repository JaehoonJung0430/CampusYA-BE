package com.campusya.dto.user;

import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.enums.MajorType;
import lombok.Builder;

@Builder
public record UserDepartmentResponseDto(
        Long departmentId,
        String departmentName,
        MajorType majorType
) {
    public static UserDepartmentResponseDto from(UserDepartment userDepartment) {
        return UserDepartmentResponseDto.builder()
                .departmentId(userDepartment.getDepartment().getId())
                .departmentName(userDepartment.getDepartment().getName())
                .majorType(userDepartment.getId().getMajorType())
                .build();
    }
}