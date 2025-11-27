package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatRoom;
import lombok.Builder;

@Builder
public record AiChatRoomDetailResponseDto(
    Long chatRoomId,
    String title,
    Boolean isPinned,
    Long characterId,
    String characterName,
    String characterImageUrl
) {
    public static AiChatRoomDetailResponseDto from(AiChatRoom room) {
        return AiChatRoomDetailResponseDto.builder()
                .chatRoomId(room.getId())
                .title(room.getTitle())
                .isPinned(room.getIsPinned())
                .characterId(room.getCharacter().getId())
                .characterName(room.getCharacter().getName())
                // [수정] 복잡한 로직 제거 -> 그냥 대표 이미지 사용
                .characterImageUrl(room.getCharacter().getSelectionImageUrl())
                .build();
    }
}