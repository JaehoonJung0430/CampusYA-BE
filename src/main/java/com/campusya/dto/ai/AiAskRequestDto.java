package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AiAskRequestDto(
        @Schema(description = "채팅방 ID (null이면 새 채팅방 생성)", example = "1", nullable = true)
        Long roomId, // 👈 [추가]

        @NotBlank(message = "질문 내용은 필수입니다.")
        @Schema(description = "AI에게 보낼 사용자 질문", example = "안녕?")
        String question
) {
}