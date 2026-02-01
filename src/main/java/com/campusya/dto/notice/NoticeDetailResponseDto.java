package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeDetailResponseDto(
        @Schema(description = "공지사항 ID") Long noticeId,
        @Schema(description = "소속 학과 ID (학교 전체 공지면 null)") Long departmentId, // 👈 추가
        @Schema(description = "소속 학과/기관명 (예: 컴퓨터공학과, 학교 전체 공지)") String departmentName, // 👈 추가
        @Schema(description = "제목") String title,
        @Schema(description = "공지사항 카테고리")String category,
        @Schema(description = "AI 3줄 요약") String summary,
        @Schema(description = "본문 (Markdown)") String content,
        @Schema(description = "조회수") long viewCount,
        @Schema(description = "스크랩 수") int scrapCount,
        @Schema(description = "스크랩 여부") boolean isScrapped,
        @Schema(description = "원본 URL") String originalUrl,
        @Schema(description = "게시일") LocalDateTime createdAt,
        @Schema(description = "수정일") LocalDateTime updatedAt
) {
    public static NoticeDetailResponseDto from(Notice notice, boolean isScrapped) {
        // [Sprint 3] 학과 정보 매핑
        String deptName = (notice.getDepartment() != null) ? notice.getDepartment().getName() : "학교 전체 공지";
        Long deptId = (notice.getDepartment() != null) ? notice.getDepartment().getId() : null;

        return NoticeDetailResponseDto.builder()
                .noticeId(notice.getId())
                .departmentId(deptId)     // 👈 매핑
                .departmentName(deptName) // 👈 매핑
                .title(notice.getTitle())
                .category(notice.getCategory())
                .summary(notice.getSummary())
                .content(notice.getContent())
                .viewCount(notice.getViewCount())
                .scrapCount(notice.getScrapCount())
                .isScrapped(isScrapped)
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .updatedAt(notice.getUpdatedAt())
                .build();
    }
}