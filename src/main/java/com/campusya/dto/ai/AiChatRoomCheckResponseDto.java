package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record AiChatRoomCheckResponseDto(
        @Schema(description = "이미 존재하는 채팅방이 있는지 여부")
        boolean exists,

        @Schema(description = "존재한다면 해당 채팅방 ID (없으면 null)")
        Long chatRoomId
) {
    public static AiChatRoomCheckResponseDto found(Long chatRoomId) {
        return new AiChatRoomCheckResponseDto(true, chatRoomId);
    }

    public static AiChatRoomCheckResponseDto notFound() {
        return new AiChatRoomCheckResponseDto(false, null);
    }
}