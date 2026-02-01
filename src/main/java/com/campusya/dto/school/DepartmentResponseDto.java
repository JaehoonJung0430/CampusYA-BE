package com.campusya.dto.school;

import com.campusya.domain.school.Department;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record DepartmentResponseDto(
        @Schema(description = "학과 고유 ID (전체 공지일 경우 null)", example = "101")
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

    // [Sprint 3] Task 4: '전체 공지' 선택지를 위한 정적 메서드 추가
    public static DepartmentResponseDto all() {
        return DepartmentResponseDto.builder()
                .departmentId(null)
                .name("전체 공지")
                .build();
    }
}