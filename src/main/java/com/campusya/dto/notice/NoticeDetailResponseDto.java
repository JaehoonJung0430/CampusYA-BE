package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.school.Department;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Builder
public record NoticeDetailResponseDto(
        @Schema(description = "공지사항 ID") Long noticeId,
        @Schema(description = "대표 소속 학과 ID (전체공지면 null, 여러 개면 첫 번째 ID)") Long departmentId,
        @Schema(description = "소속 학과/기관명 (예: 컴퓨터공학과, 인공지능학과)") String departmentName,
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
        String deptName;
        Long deptId = null;

        if (notice.getDepartments() == null || notice.getDepartments().isEmpty()) {
            deptName = "학교 전체 공지";
        } else {
            // 이름은 콤마로 연결
            deptName = notice.getDepartments().stream()
                    .map(Department::getName)
                    .collect(Collectors.joining(", "));
            // ID는 편의상 첫 번째 학과의 ID를 반환 (상세 화면에서 학과 이동 링크 등에 사용 가능)
            deptId = notice.getDepartments().get(0).getId();
        }

        return NoticeDetailResponseDto.builder()
                .noticeId(notice.getId())
                .departmentId(deptId)
                .departmentName(deptName)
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