package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * SSE 스트리밍의 마지막에 프론트엔드로 전달되는 메타데이터
 * 프론트엔드는 이 messageId를 받아야 평가(Like/Dislike) API를 호출할 수 있습니다.
 */
public record AiStreamMetadataDto(
        @Schema(description = "채팅방 ID")
        Long chatRoomId,

        @Schema(description = "방금 생성이 완료된 AI 메시지 ID")
        Long messageId
) {
}