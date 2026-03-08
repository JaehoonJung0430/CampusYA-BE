package com.campusya.dto.ai;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;

public record AiEvaluationRequestDto(
        @NotNull(message = "평가 여부(isLiked)는 필수입니다.") 
        @Schema(description = "평가 상태 (true: 좋아요, false: 싫어요). \n* true(좋아요)일 경우 reasonCode와 comment는 전송하지 않아도 됩니다.", example = "false")
        Boolean isLiked,
        
        @Schema(description = "싫어요 사유 코드 (선택)", example = "HALLUCINATION", nullable = true)
        String reasonCode,
        
        @Schema(description = "주관식 피드백 (선택)", nullable = true)
        String comment,
        
        @Schema(description = "유저 화면 문맥 정보 (질문 당시 보고 있던 화면의 상태를 정확히 전송)", nullable = true)
        AiUserContextDto userContext
) {
}