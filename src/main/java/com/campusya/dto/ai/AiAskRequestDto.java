package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record AiAskRequestDto(
        @Schema(description = "AI에게 보낼 사용자 질문", example = "교환학생 가려면 학점 몇 점이어야 해?")
        @NotBlank(message = "질문 내용은 필수입니다.")
        String question,

        @Schema(description = "내부 DB(커뮤니티/공지) 검색 여부. true면 RAG 수행, false면 일반 대화", example = "true")
        Boolean searchInternalData
) {
}