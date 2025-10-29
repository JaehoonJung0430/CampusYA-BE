package com.campusya.dto.ai;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record AiAskRequestDto(
        @NotBlank(message = "질문 내용은 필수입니다.")
        String question,

        // 이 값이 true이면 DB 검색(RAG), false이면 일반 대화
        Boolean searchInternalData
) {
}