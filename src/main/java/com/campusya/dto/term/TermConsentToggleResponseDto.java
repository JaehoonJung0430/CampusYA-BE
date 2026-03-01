package com.campusya.dto.term;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record TermConsentToggleResponseDto(
        @Schema(description = "토글을 수행한 약관 ID", example = "5")
        Long termId,
        
        @Schema(description = "현재 동의 상태 (true: 동의됨/On, false: 철회됨/Off)", example = "true")
        Boolean isAgreed
) {
}