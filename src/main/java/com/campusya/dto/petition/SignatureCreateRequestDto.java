package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignatureCreateRequestDto(
        @NotBlank(message = "동의 메시지는 필수입니다.")
        @Size(max = 500, message = "메시지는 500자 이내로 작성해주세요.")
        @Schema(description = "동의 메시지", example = "동의합니다. 학생들의 학습권 보장이 시급합니다.")
        String message
) {
}