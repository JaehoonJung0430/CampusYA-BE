package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record EmailSendRequestDto(
        @Schema(description = "인증번호를 받을 학교 이메일", example = "test@hongik.ac.kr")
        @NotBlank(message = "이메일은 필수 입력값입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @Schema(description = "선택한 캠퍼스의 고유 ID", example = "1")
        @NotNull(message = "캠퍼스 ID는 필수입니다.")
        Long campusId
) {
}