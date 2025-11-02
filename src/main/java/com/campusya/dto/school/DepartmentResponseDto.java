package com.campusya.dto.school;

import com.campusya.domain.school.Department;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record DepartmentResponseDto(
        @Schema(description = "학과 고유 ID", example = "101")
        Long departmentId,
        
        @Schema(description = "학과 이름", example = "컴퓨터공학과")
        String name
) {
    public static DepartmentResponseDto from(Department department) {
        return DepartmentResponseDto.builder()
                .departmentId(department.getId())
                .name(department.getName())
                .build();
    }
}