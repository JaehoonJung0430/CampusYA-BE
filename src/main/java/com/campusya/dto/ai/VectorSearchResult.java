package com.campusya.dto.ai;

/**
 * Native Query에서 ID와 Vector 거리(Distance)만 조회하기 위한 Projection
 */
public interface VectorSearchResult {
    Long getId();
    Double getDistance();
}