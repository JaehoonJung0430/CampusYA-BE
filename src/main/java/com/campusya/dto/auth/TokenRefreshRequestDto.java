package com.campusya.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record TokenRefreshRequestDto(
        @NotBlank(message = "Refresh Token is required.")
        String refreshToken
) {
}