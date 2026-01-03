package com.campusya.dto.report;

import com.campusya.domain.report.ReportReason;
import com.campusya.domain.enums.ReportTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ReportReasonResponseDto(
        @Schema(description = "신고 사유 ID")
        Long reasonId,

        @Schema(description = "신고 사유 내용")
        String content,

        @Schema(description = "신고 대상 타입 (POST, COMMENT, AI_RESPONSE 등)")
        ReportTargetType targetType
) {
    public static ReportReasonResponseDto from(ReportReason entity) {
        return ReportReasonResponseDto.builder()
                .reasonId(entity.getId())
                // [수정] entity.getContent() -> entity.getReasonName()으로 변경
                // 엔티티의 reasonName을 DTO의 content 필드에 매핑
                .content(entity.getReasonName())
                .targetType(entity.getTargetType())
                .build();
    }
}