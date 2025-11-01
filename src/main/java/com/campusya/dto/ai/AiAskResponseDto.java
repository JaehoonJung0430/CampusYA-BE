package com.campusya.dto.ai;

import lombok.Builder;

@Builder
public record AiAskResponseDto(
        Long aiHistoryId,
        String answer
) {
}