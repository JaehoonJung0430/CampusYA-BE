package com.campusya.dto.ai;

import lombok.Builder;

@Builder
public record AiTopQuestionResponseDto(
        Long topQuestionId,
        String question
) {
}