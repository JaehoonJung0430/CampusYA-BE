package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service 레이어에서 파싱을 끝내서 넘겨주므로, 
 * Entity에 직접 의존하던 기존 from() 메서드를 삭제하고 순수 Record로 유지합니다.
 */
@Builder
public record AiChatMessageResponseDto(
        @Schema(description = "채팅방 ID")
        Long chatRoomId,

        @Schema(description = "메시지 ID")
        Long messageId,

        @Schema(description = "부모 메시지 ID (트리 UI 구성용)", nullable = true)
        Long parentMessageId,

        @Schema(description = "화자 (USER / ASSISTANT)")
        String role,

        @Schema(description = "메시지 내용")
        String content,

        @Schema(description = "참고 자료 (ASSISTANT일 경우)")
        List<AiSourceDto> sources,

        @Schema(description = "생성 시간")
        LocalDateTime createdAt
) {}