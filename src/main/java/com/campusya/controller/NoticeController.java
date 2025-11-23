package com.campusya.controller;

import com.campusya.domain.enums.NoticeSortType; // 👈 Enum 임포트
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto; // 👈 변경
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Notice", description = "공지사항 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "공지사항 목록 조회", 
               description = "공지사항 목록을 조회합니다. 정렬 기능을 제공합니다.")
    @GetMapping
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @Parameter(description = "검색할 공지사항 제목 키워드 (선택 사항)", example = "장학금") 
            @RequestParam(required = false) String query,
            
            // 👇 [수정] Enum 정렬
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "페이지 크기", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "정렬 기준 (기본값: LATEST)")
            @RequestParam(defaultValue = "LATEST") NoticeSortType sort
    ) {
        Pageable pageable = PageRequest.of(page, size, sort.getSort());
        Page<NoticeListResponseDto> notices = noticeService.getNotices(query, pageable);
        return ResponseEntity.ok(notices);
    }

    @Operation(summary = "공지사항 상세 조회", 
               description = "공지사항의 상세 내용(Markdown 본문)을 조회합니다. 조회수가 1 증가합니다.")
    @GetMapping("/{noticeId}")
    public ResponseEntity<NoticeDetailResponseDto> getNoticeDetail(@PathVariable Long noticeId) {
        NoticeDetailResponseDto response = noticeService.getNoticeDetail(noticeId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "공지사항 스크랩 토글", description = "특정 공지사항을 스크랩(보관)하거나 취소합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "토글 성공", content = @Content(schema = @Schema(implementation = ScrapResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "존재하지 않는 공지사항", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/{noticeId}/scrap") // 👈 URL 변경
    public ResponseEntity<ScrapResponseDto> toggleNoticeScrap(@PathVariable Long noticeId) {
        ScrapResponseDto response = noticeService.toggleNoticeScrap(noticeId);
        return ResponseEntity.ok(response);
    }
}