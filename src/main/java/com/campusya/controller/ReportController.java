package com.campusya.controller;

import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;
import com.campusya.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/reasons")
    public ResponseEntity<List<ReportReasonResponseDto>> getReportReasons() {
        List<ReportReasonResponseDto> reasons = reportService.getReportReasons();
        return ResponseEntity.ok(reasons);
    }

    @PostMapping
    public ResponseEntity<Void> createReport(@RequestBody @Validated ReportCreateRequestDto dto) {
        reportService.createReport(dto);
        return ResponseEntity.ok().build();
    }
}