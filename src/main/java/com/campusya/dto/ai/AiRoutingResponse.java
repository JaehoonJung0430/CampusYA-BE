package com.campusya.dto.ai;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;

import java.util.List;

public record AiRoutingResponse(
        List<AiSearchType> intents,
        List<String> searchQueries, // 기존: 벡터 검색용 문장 (예: "교환학생 자매대학 파견 조건")
        List<String> keywords,      // 🔴 [신규 추가] GIN 인덱스용 핵심 명사 (예: ["교환학생", "파견", "자매대학"])
        AiSearchStrategy strategy,
        boolean needsSearch,
        String reasoning
) {}