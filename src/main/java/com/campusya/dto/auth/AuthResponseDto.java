package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record AuthResponseDto(
        @Schema(description = "API 접근 시 사용할 JWT Access Token", example = "eyJhbGciOi...")
        String accessToken,
        @Schema(description = "Access Token 만료 시 재발급에 사용할 JWT Refresh Token", example = "eyJhbGciOi...")
        String refreshToken,
        @Schema(description = "재가입(계정 부활) 여부. true일 경우 프론트에서 '환영' 메시지 표시", example = "false")
        Boolean isReactivated
) {
}