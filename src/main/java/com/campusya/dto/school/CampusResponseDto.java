package com.campusya.dto.school;

import com.campusya.domain.school.Campus;
import lombok.Builder;

@Builder
public record CampusResponseDto(
        Long campusId,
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