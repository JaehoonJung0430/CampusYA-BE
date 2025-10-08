package com.campusya.dto.auth;

import lombok.Builder;

@Builder
public record ProfileSetupResponseDto(
        String nickname,
        String characterImageUrl
) {
}