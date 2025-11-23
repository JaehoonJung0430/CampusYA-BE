package com.campusya.dto.scrap;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ScrapResponseDto(
        @Schema(description = "갱신된 총 스크랩 수")
        int scrapCount,
        
        @Schema(description = "현재 스크랩 상태 (true: 스크랩됨, false: 취소됨)")
        boolean isScrapped
) {
}