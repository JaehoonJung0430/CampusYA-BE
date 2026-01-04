package com.campusya.controller;

import com.campusya.domain.enums.NoticeSortType;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto;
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

import java.util.List;

@Tag(name = "Notice", description = "공지사항 조회 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping("/categories")
    @Operation(summary = "공지사항 카테고리 목록 조회", description = "현재 캠퍼스에 존재하는 카테고리 목록을 반환합니다.")
    public ResponseEntity<List<String>> getCategories() {
        return ResponseEntity.ok(noticeService.getNoticeCategories());
    }

    @GetMapping
    @Operation(summary = "공지사항 목록 조회 (필터링/검색/정렬)", 
               description = "카테고리, 검색어, 정렬 조건을 기반으로 공지사항을 조회합니다.")
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @Parameter(description = "카테고리 필터") @RequestParam(required = false) String category,
            @Parameter(description = "검색어") @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "POPULAR", "VIEW"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        // Enum을 사용한 정렬 매핑 (안전)
        NoticeSortType sortType;
        try {
            if ("SCRAP".equalsIgnoreCase(sort)) sort = "POPULAR"; // 호환성
            sortType = NoticeSortType.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            sortType = NoticeSortType.LATEST;
        }

        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(noticeService.getNotices(category, query, pageable));
    }

    @Operation(summary = "공지사항 상세 조회", description = "공지사항의 상세 내용을 조회합니다.")
    @GetMapping("/{noticeId}")
    public ResponseEntity<NoticeDetailResponseDto> getNoticeDetail(@PathVariable Long noticeId) {
        return ResponseEntity.ok(noticeService.getNoticeDetail(noticeId));
    }

    @Operation(summary = "공지사항 스크랩 토글", description = "특정 공지사항을 스크랩(보관)하거나 취소합니다.")
    @PostMapping("/{noticeId}/scrap")
    public ResponseEntity<ScrapResponseDto> toggleNoticeScrap(@PathVariable Long noticeId) {
        return ResponseEntity.ok(noticeService.toggleNoticeScrap(noticeId));
    }
}