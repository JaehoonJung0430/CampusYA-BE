package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
// import jakarta.validation.constraints.NotNull; // 👈 삭제 (필수 아님)

public record AiChatRoomCreateRequestDto(
        @Schema(description = "대화할 캐릭터의 ID (생략 시 현재 유저가 선택한 메인 캐릭터 사용)", example = "1", nullable = true)
        Long characterId // 👈 Optional
) {
}