package com.campusya.dto.ai;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;

import java.util.List;

// Gemini가 반환할 JSON 구조와 일치해야 합니다.
public record AiRoutingResponse(
        List<AiSearchType> intents,   // 검색 대상 (NOTICE, POST...)
        List<String> keywords,        // 검색어 리스트
        AiSearchStrategy strategy,    // 검색 전략 (RECENCY, POPULAR...)
        boolean needsSearch,          // 검색 필요 여부
        String reasoning              // 판단 이유 (디버깅용)
) {
}