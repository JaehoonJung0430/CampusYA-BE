// src/main/java/com/campusya/dto/ai/RandomGreetingResponseDto.java
package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record RandomGreetingResponseDto(
        @Schema(description = "랜덤 AI 인사말")
        String aiGreeting,
        @Schema(description = "랜덤 홈 화면 캐릭터 이미지 URL")
        String homeCharacterImageUrl
) {
}