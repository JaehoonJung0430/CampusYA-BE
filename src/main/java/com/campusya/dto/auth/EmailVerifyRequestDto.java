// src/main/java/com/campusya/dto/auth/EmailVerifyRequestDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "회원가입 2단계: 이메일 인증번호 확인 DTO")
public record EmailVerifyRequestDto(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "유효한 이메일 형식이 아닙니다.")
        @Schema(description = "인증번호를 받은 학교 이메일", example = "c311158@g.hongik.ac.kr") // 👈 [수정]
        String email,

        @NotBlank(message = "인증번호는 필수입니다.")
        @Schema(description = "이메일로 받은 6자리 인증번호", example = "123456")
        String code
) {
}