package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record TokenRefreshRequestDto(
        @Schema(description = "로그인 시 발급받았던 Refresh Token")
        @NotBlank(message = "RefreshToken은 필수입니다.")
        String refreshToken
) {
}