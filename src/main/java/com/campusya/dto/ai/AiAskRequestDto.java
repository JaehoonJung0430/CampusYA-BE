package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;

public record AiAskRequestDto(
        @Schema(description = "채팅방 ID (null이면 새 방 생성)")
        Long roomId,

        // 답변 재생성 및 브랜칭을 위해 어떤 메시지의 답장인지 지정
        @Schema(description = "부모 메시지 ID (null이면 해당 방의 최신 메시지에 이어가거나 새 방 첫 메시지)")
        Long parentMessageId,

        @Schema(description = "질문 내용")
        String question,

        @Schema(description = "강제 검색 여부")
        Boolean forceSearch,

        @Schema(description = "문맥으로 고정할 공지사항 ID (선택)", example = "10")
        Long refNoticeId,

        @Schema(description = "문맥으로 고정할 게시글 ID (선택)", example = "55")
        Long refPostId,

        @Schema(description = "문맥으로 고정할 청원 ID (선택)", example = "7")
        Long refPetitionId
) {}