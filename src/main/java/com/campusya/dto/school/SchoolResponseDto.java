package com.campusya.dto.school;

import com.campusya.domain.school.School;
import lombok.Builder;

@Builder
public record SchoolResponseDto(
        Long schoolId,
        String name
) {
    // School 엔티티를 SchoolResponseDto로 변환하는 정적 메소드
    public static SchoolResponseDto from(School school) {
        return SchoolResponseDto.builder()
                .schoolId(school.getId())
                .name(school.getName())
                .build();
    }
}