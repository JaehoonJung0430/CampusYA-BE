package com.campusya.domain.enums;

/**
 * AI 채팅 내 유저 마이크로 인터랙션 종류 (Analytics Layer)
 */
public enum AiInteractionType {
    /**
     * 출처 링크로 완전히 이동 (클릭)
     * Metadata 필수: sourceType(NOTICE/POST/PETITION), sourceId(Long)
     */
    SOURCE_CLICK,

    /**
     * 출처 내용을 채팅창 내에서 아코디언/더보기로 펼쳐봄
     * Metadata 필수: sourceType(NOTICE/POST/PETITION), sourceId(Long)
     */
    SOURCE_EXPAND,

    /**
     * AI 답변 텍스트 복사
     */
    COPY_TEXT
}