package com.campusya.controller;

import com.campusya.domain.enums.ReportTargetType;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;
import com.campusya.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Report", description = "신고 기능 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "신고 사유 목록 조회", description = "신고 대상 타입(targetType)에 맞는 사유 목록을 조회합니다. 파라미터가 없으면 전체 조회합니다.")
    @ApiResponse(responseCode = "200", description = "신고 사유 목록 조회 성공")
    @GetMapping("/reasons")
    public ResponseEntity<List<ReportReasonResponseDto>> getReportReasons(
            @Parameter(description = "신고 대상 타입 (POST, COMMENT, AI_RESPONSE, PETITION)") 
            @RequestParam(required = false) ReportTargetType targetType
    ) {
        // Service 메서드 호출 시 targetType 전달
        List<ReportReasonResponseDto> reasons = reportService.getReportReasons(targetType);
        return ResponseEntity.ok(reasons);
    }

    @Operation(summary = "신고 접수", description = "게시글(POST), 댓글(COMMENT), AI 답변(AI_RESPONSE), 청원(PETITION)을 신고합니다. (1인당 1콘텐츠 1회 신고)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "신고 접수 성공"),
            @ApiResponse(responseCode = "400", description = "이미 신고한 콘텐츠이거나, 대상 타입과 사유가 일치하지 않는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping
    public ResponseEntity<Void> createReport(@RequestBody @Validated ReportCreateRequestDto dto) {
        reportService.createReport(dto);
        return ResponseEntity.ok().build();
    }
}