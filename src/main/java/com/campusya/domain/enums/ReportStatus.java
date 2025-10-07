package com.campusya.domain.enums;

public enum ReportStatus {
    PENDING,    // 신고 접수 (처리 대기)
    REVIEWING,  // 검토 중
    RESOLVED,   // 처리 완료 (조치됨)
    REJECTED    // 반려됨 (조치 불필요)
}