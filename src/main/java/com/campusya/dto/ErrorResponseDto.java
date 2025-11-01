package com.campusya.dto;

import lombok.Builder;

@Builder
public record ErrorResponseDto(
        String errorCode, // 예: "TOKEN_LIMIT_EXCEEDED"
        String message    // 예: "일일 토큰 사용량을 모두 소진했습니다."
) {
}