package com.campusya.dto.report;

import com.campusya.domain.enums.ReportTargetType;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record ReportCreateRequestDto(
        @Schema(description = "신고할 대상의 고유 ID (게시글 ID, 댓글 ID, AI 이력 ID)", example = "123")
        @NotNull(message = "신고 대상 ID는 필수입니다.")
        Long targetId,

        @Schema(description = "신고 대상의 타입", example = "POST")
        @NotNull(message = "신고 대상 타입은 필수입니다.")
        ReportTargetType targetType, // Swagger가 자동으로 ["POST", "COMMENT", "AI_RESPONSE"] 목록을 보여줍니다.

        @Schema(description = "신고 사유 ID (GET /reports/reasons API로 조회한 값)", example = "1")
        @NotNull(message = "신고 사유 ID는 필수입니다.")
        Long reasonId,

        @Schema(description = "상세 신고 내용 (선택 사항)", example = "광고성 스팸 게시물입니다.")
        String description
) {
}