package com.campusya.dto.user;

import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.enums.MajorType;
import lombok.Builder;
import io.swagger.v3.oas.annotations.media.Schema;

@Builder
public record UserDepartmentResponseDto(
        @Schema(description = "학과 ID", example = "101")
        Long departmentId,
        @Schema(description = "학과 이름", example = "컴퓨터공학과")
        String departmentName,
        @Schema(description = "전공 구분 (주전공, 복수전공 등)", example = "PRIMARY")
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