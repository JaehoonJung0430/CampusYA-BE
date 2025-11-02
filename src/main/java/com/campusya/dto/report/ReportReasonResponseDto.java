package com.campusya.dto.report;

import com.campusya.domain.report.ReportReason;
import lombok.Builder;

@Builder
public record ReportReasonResponseDto(
        Long reasonId,
        String content
) {
    public static ReportReasonResponseDto from(ReportReason reason) {
        return ReportReasonResponseDto.builder()
                .reasonId(reason.getId())
                .content(reason.getReasonName()) 
                .build();
    }
}