package com.campusya.controller;

import com.campusya.domain.enums.NoticeSortType;
import com.campusya.dto.scrap.ScrapResponseDto;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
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

    // [Sprint 3] Task 4: 학과 목록 조회 (드롭다운용)
    @GetMapping("/departments")
    @Operation(summary = "공지사항 학과 필터 목록 조회", 
               description = "공지사항 상단 드롭다운에 표시할 학과 목록을 반환합니다. \n" +
                             "**정렬 순서:** 전체 공지 -> 내 주전공 -> 내 부/복수전공 -> 나머지(가나다순)")
    public ResponseEntity<List<DepartmentResponseDto>> getNoticeDepartments() {
        return ResponseEntity.ok(noticeService.getNoticeDepartments());
    }

    @GetMapping("/categories")
    @Operation(summary = "공지사항 카테고리 목록 조회", description = "현재 선택된 탭(전체/특정 학과)에 존재하는 카테고리 목록을 반환합니다.")
    public ResponseEntity<List<String>> getCategories(
            @Parameter(description = "학과 ID (없으면 전체 공지 카테고리, 있으면 해당 학과 카테고리)") 
            @RequestParam(required = false) Long departmentId
    ) {
        return ResponseEntity.ok(noticeService.getNoticeCategories(departmentId));
    }

    @GetMapping
    @Operation(summary = "공지사항 목록 조회 (다중 카테고리 필터링)", 
               description = "카테고리(다중 선택 가능), 검색어, 학과, 정렬 조건을 기반으로 공지사항을 조회합니다.")
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @Parameter(description = "학과 ID (null: 전체 공지, 값 있음: 해당 학과 공지)") 
            @RequestParam(required = false) Long departmentId,
            @Parameter(description = "카테고리 목록 (예: ?categories=학사,장학)") 
            @RequestParam(required = false) List<String> categories,
            @Parameter(description = "검색어") @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "POPULAR", "VIEW"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        NoticeSortType sortType;
        try {
            if ("SCRAP".equalsIgnoreCase(sort)) sort = "POPULAR";
            sortType = NoticeSortType.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            sortType = NoticeSortType.LATEST;
        }

        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(noticeService.getNotices(departmentId, categories, query, pageable));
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