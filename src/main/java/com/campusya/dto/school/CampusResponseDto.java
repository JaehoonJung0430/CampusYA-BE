package com.campusya.dto.school;

import com.campusya.domain.school.Campus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record CampusResponseDto(
        @Schema(description = "캠퍼스 고유 ID", example = "1")
        Long campusId,
        @Schema(description = "캠퍼스 이름", example = "서울캠퍼스")
        String name
) {
    // Campus 엔티티를 CampusResponseDto로 변환하는 정적 메소드
    public static CampusResponseDto from(Campus campus) {
        return CampusResponseDto.builder()
                .campusId(campus.getId())
                .name(campus.getName())
                .build();
    }
}