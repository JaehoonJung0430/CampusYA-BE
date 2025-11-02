package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record EmailVerifyRequestDto(
        @Schema(description = "인증번호를 받은 학교 이메일", example = "test@hongik.ac.kr")
        @NotBlank(message = "이메일은 필수 입력값입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @Schema(description = "이메일로 받은 6자리 인증번호", example = "123456")
        @NotBlank(message = "인증번호는 필수 입력값입니다.")
        String code
) {
}