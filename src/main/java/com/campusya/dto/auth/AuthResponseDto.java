package com.campusya.dto.auth;

import lombok.Builder;

@Builder
public record AuthResponseDto(
        String accessToken,
        String refreshToken,
        Boolean isReactivated
) {
}