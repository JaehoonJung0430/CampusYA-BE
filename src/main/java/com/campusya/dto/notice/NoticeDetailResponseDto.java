package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeDetailResponseDto(
        @Schema(description = "공지사항 ID") Long noticeId,
        @Schema(description = "제목") String title,
        @Schema(description = "공지사항 카테고리")String category,
        @Schema(description = "AI 3줄 요약") String summary,
        @Schema(description = "본문 (Markdown)") String content,
        @Schema(description = "조회수") long viewCount,
        @Schema(description = "스크랩 수") int scrapCount, // 👈 수정
        @Schema(description = "스크랩 여부") boolean isScrapped, // 👈 수정
        @Schema(description = "원본 URL") String originalUrl,
        @Schema(description = "게시일") LocalDateTime createdAt,
        @Schema(description = "수정일") LocalDateTime updatedAt
) {
    public static NoticeDetailResponseDto from(Notice notice, boolean isScrapped) {
        return NoticeDetailResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .category(notice.getCategory())
                .summary(notice.getSummary())
                .content(notice.getContent())
                .viewCount(notice.getViewCount())
                .scrapCount(notice.getScrapCount()) // 👈 수정
                .isScrapped(isScrapped) // 👈 수정
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .updatedAt(notice.getUpdatedAt())
                .build();
    }
}