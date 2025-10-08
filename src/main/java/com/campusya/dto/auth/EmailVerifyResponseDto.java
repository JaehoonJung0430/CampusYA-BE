package com.campusya.dto.auth;

import lombok.Builder;

@Builder
public record EmailVerifyResponseDto(
        String registrationToken
) {
}