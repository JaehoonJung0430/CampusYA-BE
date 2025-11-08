package com.campusya.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

@Builder
public record PasswordUpdateRequestDto(

        @Schema(description = "현재 사용 중인 비밀번호", example = "currentPassword123!")
        @NotBlank(message = "현재 비밀번호는 필수입니다.")
        String currentPassword,

        @Schema(description = "새로 설정할 비밀번호 (8~16자, 영문/숫자/특수문자 포함)", example = "newPassword123!")
        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @Pattern(
                // 이 정규표현식은 'ProfileSetupRequestDto'에서 사용한 것과 동일합니다.
                regexp = "^(?=.*[!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z0-9!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,16}$",
                message = "비밀번호는 8~16자의 영문 대소문자, 숫자, 특수문자를 포함해야 합니다."
        )
        String newPassword
) {
}