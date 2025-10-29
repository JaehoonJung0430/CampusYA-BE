package com.campusya.dto.ai;

import com.campusya.domain.ai.AiHistory;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AiHistoryResponseDto(
        Long aiHistoryId,
        String question,
        String answer,
        LocalDateTime createdAt
) {
    public static AiHistoryResponseDto from(AiHistory aiHistory) {
        return AiHistoryResponseDto.builder()
                .aiHistoryId(aiHistory.getId())
                .question(aiHistory.getQuestion())
                .answer(aiHistory.getAnswer())
                .createdAt(aiHistory.getCreatedAt())
                .build();
    }
}