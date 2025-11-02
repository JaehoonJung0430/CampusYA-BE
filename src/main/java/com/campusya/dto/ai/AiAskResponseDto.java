package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import lombok.Builder;

import java.util.List; // 👈 임포트

@Builder
public record AiAskResponseDto(
        @Schema(description = "AI 대화 이력 ID")
        Long aiHistoryId,

        @Schema(description = "AI가 생성한 답변")
        String answer,

        @Schema(description = "AI가 답변을 위해 참고한 출처 목록 (RAG 사용 시)") // 👈 [추가]
        List<AiSourceDto> sources
) {
}