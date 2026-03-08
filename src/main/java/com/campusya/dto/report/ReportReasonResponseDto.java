package com.campusya.dto.report;

import com.campusya.domain.report.ReportReason;
import com.campusya.domain.enums.ReportTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.List;
import java.util.stream.Collectors;

@Builder
public record ReportReasonResponseDto(
        @Schema(description = "신고 사유 ID")
        Long reasonId,

        @Schema(description = "신고 사유 내용")
        String content,

        @Schema(description = "신고 대상 타입 (POST, COMMENT, AI_RESPONSE 등)")
        ReportTargetType targetType,

        @Schema(description = "하위 신고 사유 목록 (소분류)")
        List<ReportReasonResponseDto> subReasons
) {
    public static ReportReasonResponseDto from(ReportReason entity) {
        // 하위 사유가 있으면 재귀적으로 변환하여 리스트에 담습니다.
        // Lazy Loading으로 인해 실제 자식 데이터를 가져올 때만 쿼리가 발생합니다.
        List<ReportReasonResponseDto> subReasonsDto = null;
        if (entity.getChildren() != null && !entity.getChildren().isEmpty()) {
            subReasonsDto = entity.getChildren().stream()
                    // 활성화된 자식 사유만 포함
                    .filter(ReportReason::getIsActive) 
                    .map(ReportReasonResponseDto::from)
                    .collect(Collectors.toList());
        }

        return ReportReasonResponseDto.builder()
                .reasonId(entity.getId())
                .content(entity.getReasonName())
                .targetType(entity.getTargetType())
                .subReasons(subReasonsDto) // [추가] 하위 사유 리스트
                .build();
    }
}