// src/main/java/com/campusya/dto/auth/LoginRequestDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "로그인 요청 DTO")
public record LoginRequestDto(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "유효한 이메일 형식이 아닙니다.")
        @Schema(description = "가입 시 사용한 학교 이메일", example = "c311158@g.hongik.ac.kr") // 👈 [수정]
        String email,

        @NotBlank(message = "비밀번호는 필수입니다.")
        @Schema(description = "설정한 비밀번호", example = "Password123!")
        String password
) {
}