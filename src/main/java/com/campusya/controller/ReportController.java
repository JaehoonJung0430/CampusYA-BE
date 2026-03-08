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

    @Operation(
            summary = "신고 사유 목록 조회", 
            description = "신고 대상 타입(targetType)에 맞는 사유 목록을 조회합니다. 파라미터가 없으면 전체 조회합니다.<br><br>" +
                          "**[🚨 AI_RESPONSE (AI 답변 신고) 조회 가이드]**<br>" +
                          "- AI 신고 사유는 **대분류(1 Depth)와 소분류(2 Depth)의 계층형 트리 구조**로 반환됩니다.<br>" +
                          "- 응답 배열의 최상위는 항상 대분류(`level=1`)이며, 각 항목의 `subReasons` 필드 안에 소분류 목록이 들어있습니다.<br>" +
                          "- 프론트엔드에서는 이 API를 한 번만 호출하여 받아온 트리 데이터로 UI를 구성하시면 됩니다."
    )
    @ApiResponse(responseCode = "200", description = "신고 사유 목록 조회 성공")
    @GetMapping("/reasons")
    public ResponseEntity<List<ReportReasonResponseDto>> getReportReasons(
            @Parameter(description = "신고 대상 타입 (POST, COMMENT, AI_RESPONSE, PETITION)") 
            @RequestParam(required = false) ReportTargetType targetType
    ) {
        // Service 메서드 호출 시 targetType 전달 (AI의 경우 대분류-소분류 트리가 반환됨)
        List<ReportReasonResponseDto> reasons = reportService.getReportReasons(targetType);
        return ResponseEntity.ok(reasons);
    }

    @Operation(
            summary = "신고 접수", 
            description = "게시글(POST), 댓글(COMMENT), AI 답변(AI_RESPONSE), 청원(PETITION)을 신고합니다. (1인당 1콘텐츠 1회 신고)<br><br>" +
                          "**[🚨 AI_RESPONSE (AI 답변 신고) 접수 가이드 (3-Depth)]**<br>" +
                          "1. **`reasonId`**: 반드시 **소분류(2 Depth)의 ID**를 전송해야 합니다.<br>" +
                          "2. **예외 처리 (`그냥 별로예요`)**: 해당 사유는 하위 소분류가 없습니다. 이 항목을 선택한 경우 예외적으로 해당 1-Depth의 `reasonId`를 그대로 전송합니다.<br>" +
                          "3. **`description`**: 사용자가 직접 작성하는 상세 사유(3 Depth)는 이 필드에 담아 전송합니다."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "신고 접수 성공"),
            @ApiResponse(responseCode = "400", description = "이미 신고한 콘텐츠이거나, AI 신고 시 소분류(2-Depth) ID를 보내지 않은 경우 등 유효성 검사 실패", 
                         content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping
    public ResponseEntity<Void> createReport(@RequestBody @Validated ReportCreateRequestDto dto) {
        reportService.createReport(dto);
        return ResponseEntity.ok().build();
    }
}