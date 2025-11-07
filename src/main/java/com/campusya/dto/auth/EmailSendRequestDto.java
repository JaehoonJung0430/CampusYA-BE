// src/main/java/com/campusya/dto/auth/EmailSendRequestDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "회원가입 1단계: 이메일 인증번호 발송 DTO")
public record EmailSendRequestDto(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "유효한 이메일 형식이 아닙니다.")
        @Schema(description = "인증번호를 받을 학교 이메일", example = "c311158@g.hongik.ac.kr") // 👈 [수정]
        String email,

        @NotNull(message = "캠퍼스 ID는 필수입니다.")
        @Schema(description = "선택한 캠퍼스의 고유 ID", example = "1")
        Long campusId
) {
}