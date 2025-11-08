// src/main/java/com/campusya/dto/auth/PasswordResetCodeVerifyRequestDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "비밀번호 찾기 2단계: 인증번호 확인 요청 DTO")
public record PasswordResetCodeVerifyRequestDto(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "유효한 이메일 형식이 아닙니다.")
        @Schema(description = "인증번호를 받은 학교 이메일", example = "example@g.hongik.ac.kr") // 👈 [수정]
        String email,

        @NotBlank(message = "인증번호는 필수입니다.")
        @Schema(description = "이메일로 받은 6자리 인증번호", example = "123456")
        String code
) {
}