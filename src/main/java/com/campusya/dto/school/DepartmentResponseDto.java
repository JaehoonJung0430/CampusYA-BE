package com.campusya.dto.school;

import com.campusya.domain.school.Department;
import lombok.Builder;

@Builder
public record DepartmentResponseDto(
        Long departmentId,
        String name,
        boolean isPrimaryAvailable
) {
    // Department 엔티티를 DepartmentResponseDto로 변환하는 정적 메소드
    public static DepartmentResponseDto from(Department department) {
        return DepartmentResponseDto.builder()
                .departmentId(department.getId())
                .name(department.getName())
                .isPrimaryAvailable(department.getIsPrimaryAvailable())
                .build();
    }
}