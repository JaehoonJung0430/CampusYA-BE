package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema; // 👈 Schema 임포트
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

@Builder
public record ProfileSetupRequestDto(

        @Schema(description = "설정할 닉네임 (중복 불가)", example = "캠퍼스야01")
        @NotBlank(message = "닉네임은 필수입니다.")
        String nickname,

        @Schema(description = "설정할 비밀번호 (8~16자, 영문/숫자/특수문자 포함)", example = "password123!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        // 👇 [수정] 새로운 비밀번호 규칙(Regex)과 에러 메시지 적용
        @Pattern(
                regexp = "^(?=.*[!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z0-9!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,16}$",
                message = "비밀번호는 8~16자의 영문 대소문자, 숫자, 특수문자를 포함해야 합니다."
        )
        String password
) {
}