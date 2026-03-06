package com.campusya.dto.ai;

// 🔴 [신규] DocumentChunk 테이블 Native Query 매핑용 DTO (Projection)
public interface ChunkSearchResult {
    String getSourceType();
    Long getSourceId();
    String getContent();
    Double getDistance();
}