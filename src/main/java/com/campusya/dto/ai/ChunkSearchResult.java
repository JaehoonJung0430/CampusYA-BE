package com.campusya.dto.ai;

public interface ChunkSearchResult {
    String getSourceType();
    Long getSourceId();
    String getContent();
    Double getDistance();     // 기존: 벡터 거리 (가까울수록 0에 수렴)
    Double getKeywordScore(); // 🔴 [신규 추가] GIN 키워드 매칭 점수 (높을수록 일치도 높음)
}