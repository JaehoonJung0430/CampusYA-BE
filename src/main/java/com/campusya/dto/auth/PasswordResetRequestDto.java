// src/main/java/com/campusya/dto/auth/PasswordResetRequestDto.java
package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "비밀번호 찾기 3단계: 새 비밀번호 설정 요청 DTO")
public record PasswordResetRequestDto(
        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @Pattern(
                regexp = "^(?=.*[!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z0-9!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,16}$",
                message = "비밀번호는 8~16자, 영문(대/소), 숫자, 특수문자를 모두 포함해야 합니다."
        )
        @Schema(description = "설정할 새 비밀번호 (8~16자, 영문/숫자/특수문자 포함)", example = "NewPassword123!")
        String newPassword
) {
}