// src/main/java/com/campusya/dto/auth/PasswordResetTokenResponseDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "비밀번호 찾기 2단계: 인증번호 확인 완료 응답 DTO")
public record PasswordResetTokenResponseDto(
        @Schema(description = "비밀번호 재설정 3단계를 위한 임시 토큰 (유효시간 5분)",
                example = "eyJhbGciOi...")
        String resetToken
) {
}