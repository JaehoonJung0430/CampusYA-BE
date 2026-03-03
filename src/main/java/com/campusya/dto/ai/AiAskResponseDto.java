package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record AiAskResponseDto(
        @Schema(description = "채팅방 ID (첫 질문 시 생성된 방 ID 확인용)", example = "1")
        Long chatRoomId,

        // 👇 [수정됨] aiHistoryId -> messageId 로 통일 (GET API 응답과 일치시킴)
        @Schema(description = "이번에 생성된 AI 답변 메시지의 고유 ID (추후 이어하기/재생성 시 parentMessageId로 사용)")
        Long messageId,

        @Schema(description = "화자 (ASSISTANT)", example = "ASSISTANT")
        String role,

        @Schema(description = "AI가 생성한 답변")
        String answer,

        @Schema(description = "AI가 답변을 위해 참고한 출처 목록 (RAG 사용 시)")
        List<AiSourceDto> sources,
        
        @Schema(description = "생성 일시")
        LocalDateTime createdAt
) {
    public static AiAskResponseDto from(AiChatMessage message, List<AiSourceDto> sources) {
        return AiAskResponseDto.builder()
                .chatRoomId(message.getChatRoom().getId())
                // 👇 필드명 변경 적용
                .messageId(message.getId())
                .role(message.getRole())
                .answer(message.getContent())
                .sources(sources)
                .createdAt(message.getCreatedAt())
                .build();
    }
}