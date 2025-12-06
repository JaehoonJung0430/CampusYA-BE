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
import org.springframework.data.domain.Sort; // 👈 추가
import org.springframework.data.web.PageableDefault;

import java.util.List;

@Tag(name = "Notice", description = "공지사항 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping("/categories")
    @Operation(summary = "공지사항 카테고리 목록 조회", description = "현재 캠퍼스에 존재하는 카테고리 목록을 반환합니다. (예: ['학사', '장학', '취업'])")
    public ResponseEntity<List<String>> getCategories() {
        return ResponseEntity.ok(noticeService.getNoticeCategories());
    }

    @GetMapping
    @Operation(summary = "공지사항 목록 조회 (필터링/검색/정렬)", 
               description = "카테고리, 검색어, 정렬 조건을 기반으로 공지사항을 조회합니다.")
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @Parameter(description = "카테고리 필터 (예: '장학', '학사'. 없으면 전체)") 
            @RequestParam(required = false) String category,
            
            @Parameter(description = "검색어 (제목 기준)") 
            @RequestParam(required = false) String query,
            
            @Parameter(description = "페이지 번호 (0부터 시작)") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "페이지 크기 (기본 10)") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준 (LATEST: 최신순, OLDEST: 오래된순, POPULAR: 스크랩순, VIEW: 조회순)") 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        // 1. 정렬 기준 매핑 (String -> Sort)
        Sort sortObj = Sort.by(Sort.Direction.DESC, "createdAt"); // 기본: 최신순

        if ("OLDEST".equalsIgnoreCase(sort)) {
            sortObj = Sort.by(Sort.Direction.ASC, "createdAt");
        } else if ("POPULAR".equalsIgnoreCase(sort) || "SCRAP".equalsIgnoreCase(sort)) {
            sortObj = Sort.by(Sort.Direction.DESC, "scrapCount"); // 스크랩순
        } else if ("VIEW".equalsIgnoreCase(sort)) {
            sortObj = Sort.by(Sort.Direction.DESC, "viewCount"); // 조회순
        }

        // 2. Pageable 객체 생성
        Pageable pageable = PageRequest.of(page, size, sortObj);

        // 3. 서비스 호출
        return ResponseEntity.ok(noticeService.getNotices(category, query, pageable));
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