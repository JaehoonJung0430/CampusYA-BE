package com.campusya.dto.ai;

import com.campusya.domain.enums.AiSourceType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 연구 데이터 정합성을 위한 엄격한 유저 문맥 규격
 */
public record AiUserContextDto(
        @Schema(description = "현재 유저가 챗봇을 연 화면 (예: NOTICE_DETAIL, POST_DETAIL, PETITION_DETAIL, HOME 등)", example = "NOTICE_DETAIL")
        String currentScreen,

        @Schema(description = "특정 게시물/공지사항/청원 안에서 챗봇을 열었을 경우 해당 도메인 타입 (홈 화면 등 일반 화면이면 null 전송)", example = "NOTICE", nullable = true)
        AiSourceType sourceType,

        @Schema(description = "보고 있던 특정 글의 고유 ID (홈 화면 등 일반 화면이면 null 전송)", example = "123", nullable = true)
        Long sourceId
) {
}