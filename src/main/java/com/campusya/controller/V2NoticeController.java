package com.campusya.controller.v2;

import com.campusya.domain.enums.NoticeSortType;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "V2 Notice", description = "V2 공지사항 API (로그인/비로그인 통합)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/v2/campuses/{campusId}/notices")
public class V2NoticeController {

    private final NoticeService noticeService;

    @GetMapping("/departments")
    @Operation(summary = "공지사항 학과 필터 목록 조회", description = "캠퍼스 기반 상단 드롭다운에 표시할 학과 목록을 반환합니다.")
    public ResponseEntity<List<DepartmentResponseDto>> getNoticeDepartments(@PathVariable Long campusId) {
        // V2 전용 서비스 메서드로 캠퍼스 ID 전달
        return ResponseEntity.ok(noticeService.getNoticeDepartmentsV2(campusId));
    }

    @GetMapping("/categories")
    @Operation(summary = "공지사항 카테고리 목록 조회", description = "캠퍼스 기반 현재 선택된 탭(전체/특정 학과)에 존재하는 카테고리 목록을 반환합니다.")
    public ResponseEntity<List<String>> getCategories(
            @PathVariable Long campusId,
            @RequestParam(required = false) Long departmentId
    ) {
        return ResponseEntity.ok(noticeService.getNoticeCategoriesV2(campusId, departmentId));
    }

    @GetMapping
    @Operation(summary = "공지사항 목록 조회 (다중 카테고리 필터링)", description = "캠퍼스 기반으로 카테고리, 검색어, 학과, 정렬 조건을 통해 공지사항을 조회합니다.")
    public ResponseEntity<Page<NoticeListResponseDto>> getNotices(
            @PathVariable Long campusId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) List<String> categories,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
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
        return ResponseEntity.ok(noticeService.getNoticesV2(campusId, departmentId, categories, query, pageable));
    }

    @Operation(summary = "공지사항 상세 조회", description = "캠퍼스 기반 공지사항의 상세 내용을 조회합니다.")
    @GetMapping("/{noticeId}")
    public ResponseEntity<NoticeDetailResponseDto> getNoticeDetail(
            @PathVariable Long campusId,
            @PathVariable Long noticeId
    ) {
        return ResponseEntity.ok(noticeService.getNoticeDetailV2(campusId, noticeId));
    }
}