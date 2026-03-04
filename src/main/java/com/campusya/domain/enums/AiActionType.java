package com.campusya.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * AI 대화 요청의 성격을 정의하는 Enum
 * 프론트엔드에서 API 요청 시 명시적으로 전달하여 백엔드의 로직 분기 및 로깅에 사용됩니다.
 */
@Getter
@RequiredArgsConstructor
public enum AiActionType {
    
    NEW("새로운 대화 시작"),
    REGENERATE("답변 재생성 (기존 대화 트리 분기)"),
    EDIT("과거 질문 수정 후 재생성 (기존 대화 트리 분기)");

    private final String description;
}