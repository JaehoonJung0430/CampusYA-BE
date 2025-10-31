package com.campusya.dto.report;

import com.campusya.domain.enums.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record ReportCreateRequestDto(
        @NotNull(message = "신고 대상 ID는 필수입니다.")
        Long targetId,

        @NotNull(message = "신고 대상 타입은 필수입니다.")
        ReportTargetType targetType,

        @NotNull(message = "신고 사유 ID는 필수입니다.")
        Long reasonId,

        String description // 사용자가 입력하는 상세 사유 (선택 사항)
) {
}