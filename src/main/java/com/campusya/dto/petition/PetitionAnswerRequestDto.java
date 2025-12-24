package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

// [신규] 답변 등록/수정을 위한 DTO
public record PetitionAnswerRequestDto(
        @NotBlank(message = "답변 내용은 필수입니다.")
        @Schema(description = "공식 답변 내용 (마크다운 지원)", example = "학교 본부와 협의하여 2학기 내 교체를 약속드립니다.")
        String answerContent
) {
}