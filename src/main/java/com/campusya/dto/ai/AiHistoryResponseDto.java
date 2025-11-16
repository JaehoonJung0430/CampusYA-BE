// src/main/java/com/campusya/dto/ai/AiHistoryResponseDto.java
package com.campusya.dto.ai;

import com.campusya.domain.ai.AiHistory;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.slf4j.Logger; // 👈 [신규] 로깅
import org.slf4j.LoggerFactory; // 👈 [신규] 로깅

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Builder
public record AiHistoryResponseDto(
        @Schema(description = "AI 대화 이력 ID")
        Long aiHistoryId,
        @Schema(description = "사용자 질문")
        String question,
        @Schema(description = "AI 답변")
        String answer,
        @Schema(description = "생성 일시")
        LocalDateTime createdAt,
        @Schema(description = "AI가 답변을 위해 참고한 출처 목록 (RAG 사용 시)")
        List<AiSourceDto> sources
) {
    // 👈 [신규] 로거(Logger) 인스턴스 생성
    private static final Logger log = LoggerFactory.getLogger(AiHistoryResponseDto.class);

    /**
     * [수정] AiHistory 엔티티와 ObjectMapper를 받아 DTO를 생성합니다.
     */
    public static AiHistoryResponseDto from(AiHistory aiHistory, ObjectMapper objectMapper) {
        String jsonSources = aiHistory.getSources();
        List<AiSourceDto> sourcesList;

        if (jsonSources == null || jsonSources.isBlank()) {
            sourcesList = new ArrayList<>();
        } else {
            try {
                // [신규] JSON 문자열을 List<AiSourceDto>로 역직렬화
                sourcesList = objectMapper.readValue(jsonSources, new TypeReference<List<AiSourceDto>>() {});
            } catch (Exception e) {
                // 👈 [수정] e.printStackTrace() 대신 실제 로깅 사용
                log.warn("AiHistory(id: {})의 'sources' JSON 파싱에 실패했습니다. (json: {})", aiHistory.getId(), jsonSources, e);
                sourcesList = new ArrayList<>(); // 파싱 실패 시 빈 리스트 반환
            }
        }

        return AiHistoryResponseDto.builder()
                .aiHistoryId(aiHistory.getId())
                .question(aiHistory.getQuestion())
                .answer(aiHistory.getAnswer())
                .createdAt(aiHistory.getCreatedAt())
                .sources(sourcesList) // 👈 [신규]
                .build();
    }
}