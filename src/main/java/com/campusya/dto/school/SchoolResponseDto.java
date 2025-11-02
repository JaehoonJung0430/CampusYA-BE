package com.campusya.dto.school;

import com.campusya.domain.school.School;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record SchoolResponseDto(
        @Schema(description = "학교 고유 ID", example = "1")
        Long schoolId,
        @Schema(description = "학교 이름", example = "홍익대학교")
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