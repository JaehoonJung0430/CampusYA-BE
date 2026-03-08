package com.campusya.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * AI 평가(마이크로 서베이) 실패 사유 Enum (Analytics Layer)
 */
@Getter
@RequiredArgsConstructor
public enum AiEvaluationReason {
    HALLUCINATION("사실과 다르거나 없는 정보예요"),
    OUTDATED_INFO("너무 예전 정보예요"),
    INTENT_MISMATCH("질문한 내용과 엉뚱한 대답이에요"),
    POOR_QUALITY("정보가 부실하거나 도움이 안 돼요"),
    CONTEXT_IGNORED("보고 있는 화면의 내용을 모르는 것 같아요"),
    PERSONA_BREAK("평소 말투나 성격과 달라요"),
    HIGH_LATENCY("답변이 나오는 데 너무 오래 걸렸어요"),
    FORMATTING_ERROR("글씨나 표가 깨져서 읽기 불편해요"),
    OTHERS("기타 (직접 입력)");

    private final String description;
}