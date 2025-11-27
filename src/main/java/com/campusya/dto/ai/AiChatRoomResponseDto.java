package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatRoom;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AiChatRoomResponseDto(
        @Schema(description = "채팅방 ID") Long chatRoomId,
        @Schema(description = "채팅방 제목") String title,
        @Schema(description = "캐릭터 이름") String characterName,
        @Schema(description = "캐릭터 프로필 이미지 URL") String characterProfileImageUrl,
        @Schema(description = "마지막 대화 내용 (미리보기)") String lastMessage,
        @Schema(description = "고정여부") Boolean isPinned,
        @Schema(description = "마지막 업데이트 시간") LocalDateTime updatedAt
) {
    public static AiChatRoomResponseDto from(AiChatRoom chatRoom) {
        return AiChatRoomResponseDto.builder()
                .chatRoomId(chatRoom.getId())
                .title(chatRoom.getTitle() != null ? chatRoom.getTitle() : "새로운 대화")
                .characterName(chatRoom.getCharacter().getName())
                .characterProfileImageUrl(chatRoom.getCharacter().getSelectionImageUrl()) 
                .lastMessage(chatRoom.getLastMessageContent())
                .isPinned(chatRoom.getIsPinned())
                .updatedAt(chatRoom.getUpdatedAt())
                .build();
    }
}