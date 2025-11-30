package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record AiAskResponseDto(
        @Schema(description = "채팅방 ID (첫 질문 시 생성된 방 ID 확인용)", example = "1")
        Long chatRoomId, // 👈 [필수 추가]

        @Schema(description = "AI 대화 이력 ID (Message ID)")
        Long aiHistoryId,

        @Schema(description = "화자 (ASSISTANT)", example = "ASSISTANT")
        String role, // 👈 [선택] 프론트 편의상 추가 추천

        @Schema(description = "AI가 생성한 답변")
        String answer,

        @Schema(description = "AI가 답변을 위해 참고한 출처 목록 (RAG 사용 시)")
        List<AiSourceDto> sources,
        
        @Schema(description = "생성 일시")
        LocalDateTime createdAt // 👈 [선택] UI 표시용
) {
    // 💡 Entity -> DTO 변환 편의 메서드
    public static AiAskResponseDto from(AiChatMessage message, List<AiSourceDto> sources) {
        return AiAskResponseDto.builder()
                .chatRoomId(message.getChatRoom().getId())
                .aiHistoryId(message.getId())
                .role(message.getRole())
                .answer(message.getContent())
                .sources(sources)
                .createdAt(message.getCreatedAt())
                .build();
    }
}