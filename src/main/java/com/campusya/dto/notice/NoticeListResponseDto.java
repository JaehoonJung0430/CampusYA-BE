package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeListResponseDto(
        @Schema(description = "공지사항 고유 ID") Long noticeId,
        @Schema(description = "소속 학과/기관명 (예: 컴퓨터공학과, 학교 전체 공지)") String departmentName, // 👈 추가 (스크랩 목록 식별용)
        @Schema(description = "공지사항 제목") String title,
        @Schema(description = "공지사항 카테고리") String category,
        @Schema(description = "공지사항 요약") String summary,
        @Schema(description = "조회수") long viewCount,
        @Schema(description = "스크랩 수") int scrapCount,
        @Schema(description = "원본 URL") String originalUrl,
        @Schema(description = "게시일") LocalDateTime createdAt
) {
    public static NoticeListResponseDto from(Notice notice) {
        // [Sprint 3] 학과 이름 매핑
        String deptName = (notice.getDepartment() != null) ? notice.getDepartment().getName() : "학교 전체 공지";

        return NoticeListResponseDto.builder()
                .noticeId(notice.getId())
                .departmentName(deptName) // 👈 매핑
                .title(notice.getTitle())
                .category(notice.getCategory())
                .summary(notice.getSummary())
                .viewCount(notice.getViewCount())
                .scrapCount(notice.getScrapCount())
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .build();
    }
}