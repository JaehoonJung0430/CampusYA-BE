package com.campusya.dto.ai;

import java.util.List;

public class RankingApiDto {

    // 1. 요청(Request) DTO
    public record RankRequest(
            String query,          // 사용자의 질문 (라우터가 재작성한 문장)
            List<Record> records,  // 평가할 후보 문서 리스트
            int topN,              // 반환받을 상위 문서 개수
            boolean ignoreRecordDetailsInResponse // 응답에 문서 원본 포함 여부 (네트워크 트래픽 감소 목적)
    ) {}

    public record Record(
            String id,             // 문서 고유 ID (예: NOTICE-15)
            String content         // 평가할 텍스트 (문서 본문)
    ) {}

    // 2. 응답(Response) DTO
    public record RankResponse(
            List<RankedRecord> records
    ) {}

    public record RankedRecord(
            String id,             // 순위가 매겨진 문서 ID
            double score           // 관련성 점수 (Relevance Score)
    ) {}
}
