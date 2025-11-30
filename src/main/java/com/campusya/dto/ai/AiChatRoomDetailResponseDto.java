package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.enums.AiSourceType; // 👈 추가
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record AiChatRoomDetailResponseDto(
        Long chatRoomId,
        String title,
        boolean isPinned,
        Long characterId,
        String characterName,
        String characterImageUrl,

        // 👇 [신규] 원본 소스 연결 정보
        @Schema(description = "연결된 원본 소스 타입 (없으면 null)", example = "NOTICE")
        AiSourceType sourceType,

        @Schema(description = "연결된 원본 소스 ID (없으면 null)", example = "10")
        Long sourceId
) {
    public static AiChatRoomDetailResponseDto from(AiChatRoom room) {
        return AiChatRoomDetailResponseDto.builder()
                .chatRoomId(room.getId())
                .title(room.getTitle())
                .isPinned(room.getIsPinned())
                .characterId(room.getCharacter().getId())
                .characterName(room.getCharacter().getName())
                .characterImageUrl(room.getCharacter().getSelectionImageUrl()) // AI 화면용 이미지
                .sourceType(room.getSourceType()) // 👈 매핑
                .sourceId(room.getSourceId())     // 👈 매핑
                .build();
    }
}