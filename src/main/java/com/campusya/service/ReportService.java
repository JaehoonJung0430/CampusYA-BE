package com.campusya.service;

import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;

import java.util.List;

public interface ReportService {
    List<ReportReasonResponseDto> getReportReasons();
    void createReport(ReportCreateRequestDto dto);
}