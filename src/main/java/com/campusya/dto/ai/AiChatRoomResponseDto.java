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
        @Schema(description = "마지막 업데이트 시간") LocalDateTime updatedAt
) {
    public static AiChatRoomResponseDto from(AiChatRoom chatRoom) {
        return AiChatRoomResponseDto.builder()
                .chatRoomId(chatRoom.getId())
                .title(chatRoom.getTitle() != null ? chatRoom.getTitle() : "새로운 대화")
                .characterName(chatRoom.getCharacter().getName())
                // ChatRoom에는 chat_profile_url이 없으므로 Character 엔티티의 selectionImageUrl 등을 사용하거나
                // Character 엔티티에 chatProfileUrl이 있다면 그것을 사용. 
                // (여기서는 selectionImageUrl을 사용한다고 가정)
                .characterProfileImageUrl(chatRoom.getCharacter().getSelectionImageUrl()) 
                .lastMessage(chatRoom.getLastMessageContent())
                .updatedAt(chatRoom.getUpdatedAt())
                .build();
    }
}