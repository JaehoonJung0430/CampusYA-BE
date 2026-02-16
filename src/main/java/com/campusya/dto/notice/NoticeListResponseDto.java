package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.school.Department;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Builder
public record NoticeListResponseDto(
        @Schema(description = "공지사항 고유 ID") Long noticeId,
        @Schema(description = "소속 학과/기관명 (예: 컴퓨터공학과, 인공지능학과)") String departmentName,
        @Schema(description = "공지사항 제목") String title,
        @Schema(description = "공지사항 카테고리") String category,
        @Schema(description = "공지사항 요약") String summary,
        @Schema(description = "조회수") long viewCount,
        @Schema(description = "스크랩 수") int scrapCount,
        @Schema(description = "원본 URL") String originalUrl,
        @Schema(description = "게시일") LocalDateTime createdAt
) {
    public static NoticeListResponseDto from(Notice notice) {
        // [Sprint 3] N:M 대응 - 학과 이름 연결
        String deptName;
        if (notice.getDepartments() == null || notice.getDepartments().isEmpty()) {
            deptName = "학교 전체 공지";
        } else {
            deptName = notice.getDepartments().stream()
                    .map(Department::getName)
                    .collect(Collectors.joining(", "));
        }

        return NoticeListResponseDto.builder()
                .noticeId(notice.getId())
                .departmentName(deptName)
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