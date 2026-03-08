package com.campusya.dto.ai;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;

import java.util.List;

public record AiRoutingResponse(
        List<AiSearchType> intents,
        // 🔴 [수정] 단일 키워드(keywords)에서 복수형 검색 쿼리(searchQueries)로 변경
        List<String> searchQueries, 
        AiSearchStrategy strategy,
        boolean needsSearch,
        String reasoning
) {}