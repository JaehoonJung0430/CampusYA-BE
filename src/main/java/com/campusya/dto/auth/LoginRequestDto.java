package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record LoginRequestDto(
        @Schema(description = "가입 시 사용한 학교 이메일", example = "test@hongik.ac.kr")
        @NotBlank(message = "이메일은 필수 입력값입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @Schema(description = "설정한 비밀번호", example = "password123!")
        @NotBlank(message = "비밀번호는 필수 입력값입니다.")
        String password
) {
}