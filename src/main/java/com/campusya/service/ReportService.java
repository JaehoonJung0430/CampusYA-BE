package com.campusya.service;

import com.campusya.domain.enums.ReportTargetType;
import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;

import java.util.List;

public interface ReportService {
    List<ReportReasonResponseDto> getReportReasons(ReportTargetType targetType);
    void createReport(ReportCreateRequestDto dto);
}