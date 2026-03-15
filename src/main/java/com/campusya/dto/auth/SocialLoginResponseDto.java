package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record SocialLoginResponseDto(
        @Schema(description = "이미 가입된 기존 유저인지 여부 (true: 로그인 완료, false: 회원가입 필요)")
        boolean isRegistered,

        @Schema(description = "isRegistered가 true일 경우 반환되는 로그인 성공 응답 (JWT 토큰 등)")
        AuthResponseDto authResponse,

        @Schema(description = "isRegistered가 false일 경우 반환되는 임시 가입 토큰 (헤더에 들고 학교 인증 진행)")
        String socialRegistrationToken,

        @Schema(description = "안내 메시지")
        String message
) {
}