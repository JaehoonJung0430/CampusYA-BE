package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeListResponseDto(
        @Schema(description = "공지사항 고유 ID") Long noticeId,
        @Schema(description = "공지사항 제목") String title,
        @Schema(description = "공지사항 카테고리") String category,
        @Schema(description = "공지사항 요약") String summary,
        @Schema(description = "조회수") long viewCount,
        @Schema(description = "스크랩 수") int scrapCount, // 👈 수정
        @Schema(description = "원본 URL") String originalUrl,
        @Schema(description = "게시일") LocalDateTime createdAt
) {
    public static NoticeListResponseDto from(Notice notice) {
        return NoticeListResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .category(notice.getCategory())
                .summary(notice.getSummary())
                .viewCount(notice.getViewCount())
                .scrapCount(notice.getScrapCount()) // 👈 수정
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .build();
    }
}