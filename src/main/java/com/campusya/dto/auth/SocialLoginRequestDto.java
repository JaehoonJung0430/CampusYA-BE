package com.campusya.dto.auth;

import com.campusya.domain.enums.AuthProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * 프론트엔드에서 발급받은 소셜 로그인 토큰을 백엔드로 전달하는 DTO입니다.
 */
@Builder
public record SocialLoginRequestDto(
        @NotNull(message = "로그인 제공자(provider)는 필수입니다. (KAKAO, GOOGLE, APPLE)")
        AuthProvider provider,

        @NotBlank(message = "소셜 토큰(socialToken)은 필수입니다.")
        String socialToken
) {
}