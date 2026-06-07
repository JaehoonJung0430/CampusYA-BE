package com.campusya.dto.ai;

public interface ChunkSearchResult {
    String getSourceType();
    Long getSourceId();
    String getContent();
    Double getDistance();     // 벡터 거리 (가까울수록 0에 수렴)
    Double getKeywordScore(); // GIN 키워드 매칭 점수 (높을수록 일치도 높음)
    Integer getChunkIndex();  // 원본 문서의 청크 인덱스 (Sliding Window 병합용)
}