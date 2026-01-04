package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignatureCreateRequestDto(
        @NotBlank(message = "동의 메시지는 필수입니다.")
        @Size(max = 500, message = "메시지는 500자 이내로 작성해주세요.")
        @Schema(description = "동의 메시지", example = "동의합니다. 학생들의 학습권 보장이 시급합니다.")
        String message,

        // 👇 [추가] 공개 여부 선택 (기본값 true)
        @Schema(description = "서명 공개 여부 (true: 공개, false: 비공개). 비공개 시 목록에 노출되지 않고 카운트만 됩니다.", example = "true", defaultValue = "true")
        Boolean isPublic
) {
}