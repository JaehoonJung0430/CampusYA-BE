package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;

public record AiAskRequestDto(
        @Schema(description = "채팅방 ID (null이면 새 방 생성)")
        Long roomId,

        @Schema(description = "질문 내용")
        String question,

        @Schema(description = "강제 검색 여부")
        Boolean forceSearch,

        // 👇 [신규] 특정 공지사항에 대해 질문할 때 사용
        @Schema(description = "문맥으로 고정할 공지사항 ID (선택)", example = "10")
        Long refNoticeId,

        // 👇 [신규] 특정 게시글에 대해 질문할 때 사용 (확장성 고려)
        @Schema(description = "문맥으로 고정할 게시글 ID (선택)", example = "55")
        Long refPostId,

        @Schema(description = "문맥으로 고정할 청원 ID (선택)", example = "7")
        Long refPetitionId
) {}