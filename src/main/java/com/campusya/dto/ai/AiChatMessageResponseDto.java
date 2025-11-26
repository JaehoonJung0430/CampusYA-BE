package com.campusya.dto.ai;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.dto.ai.AiSourceDto; // 기존에 만든 것 재사용
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Builder
public record AiChatMessageResponseDto(
    @Schema(description = "채팅방 ID")
        Long chatRoomId,
        @Schema(description = "메시지 ID") Long messageId,
        @Schema(description = "화자 (USER / ASSISTANT)") String role,
        @Schema(description = "메시지 내용") String content,
        @Schema(description = "참고 자료 (ASSISTANT일 경우)") List<AiSourceDto> sources,
        @Schema(description = "생성 시간") LocalDateTime createdAt
) {
    private static final Logger log = LoggerFactory.getLogger(AiChatMessageResponseDto.class);

    public static AiChatMessageResponseDto from(AiChatMessage message, ObjectMapper objectMapper) {
        List<AiSourceDto> sourcesList = new ArrayList<>();

        // sources가 있고, ASSISTANT인 경우에만 파싱
        if (message.getSources() != null && !message.getSources().isBlank()) {
            try {
                sourcesList = objectMapper.readValue(message.getSources(), new TypeReference<List<AiSourceDto>>() {});
            } catch (Exception e) {
                log.warn("JSON 파싱 실패 (MessageId: {}): {}", message.getId(), e.getMessage());
            }
        }

        return AiChatMessageResponseDto.builder()
        .chatRoomId(message.getChatRoom().getId())
                .messageId(message.getId())
                .role(message.getRole())
                .content(message.getContent())
                .sources(sourcesList)
                .createdAt(message.getCreatedAt())
                .build();
    }
}