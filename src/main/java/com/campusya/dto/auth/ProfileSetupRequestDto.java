package com.campusya.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

@Builder
public record ProfileSetupRequestDto(

        @Schema(
                description = "설정할 닉네임 (중복 불가)",
                example = "캠비"
        )
        @NotBlank(message = "닉네임은 필수입니다.")
        String nickname,

        // 👇 [수정] 비밀번호 필드에 상세한 Schema 설명을 추가합니다.
        @Schema(
                description = "설정할 비밀번호. 8~16자, 영문(대/소), 숫자, 특수문자를 **모두 포함**해야 합니다.",
                pattern = "^(?=.*[!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z0-9!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,16}$",
                example = "Password123!"
        )
        @NotBlank(message = "비밀번호는 필수입니다.")
        @Pattern(
                regexp = "^(?=.*[!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z0-9!\"#$%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,16}$",
                message = "비밀번호는 8~16자의 영문 대소문자, 숫자, 특수문자를 포함해야 합니다." // 👈 이 메시지가 GlobalExceptionHandler를 통해 반환됩니다.
        )
        String password
) {
}