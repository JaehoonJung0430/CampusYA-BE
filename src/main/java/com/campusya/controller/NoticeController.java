package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Notice", description = "공지사항 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "공지사항 목록 조회", description = "현재 로그인한 사용자의 소속 캠퍼스 공지사항 목록을 최신순으로 조회합니다. `query` 파라미터로 제목 검색이 가능합니다.")
    @ApiResponse(responseCode = "200", description = "공지사항 목록 조회 성공")
    @Parameter(name = "query", description = "검색할 공지사항 제목 키워드 (선택 사항)", example = "장학금")
    @GetMapping
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @RequestParam(required = false) String query,
            @ParameterObject Pageable pageable
    ) {
        Page<NoticeListResponseDto> notices = noticeService.getNotices(query, pageable);
        return ResponseEntity.ok(notices);
    }

    @Operation(summary = "공지사항 상세 조회", description = "특정 공지사항(`noticeId`)의 상세 내용을 조회합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "공지사항 상세 조회 성공"),
            @ApiResponse(responseCode = "400", description = "해당 ID의 공지사항이 없는 경우 (ILLEGAL_ARGUMENT)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping("/{noticeId}")
    public ResponseEntity<NoticeDetailResponseDto> getNoticeDetail(@PathVariable Long noticeId) {
        NoticeDetailResponseDto noticeDetail = noticeService.getNoticeDetail(noticeId);
        return ResponseEntity.ok(noticeDetail);
    }
}