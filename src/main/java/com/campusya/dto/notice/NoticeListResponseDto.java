package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeListResponseDto(
        @Schema(description = "공지사항 고유 ID", example = "1")
        Long noticeId,

        @Schema(description = "공지사항 제목")
        String title,

        @Schema(description = "공지사항 요약 (미리보기)") // 👈 'preview' -> 'summary'
        String summary,

        @Schema(description = "공지사항 원본 URL") // 👈 [추가]
        String originalUrl,

        @Schema(description = "원본 공지사항 게시일") // 👈 '작성일' -> '게시일'
        LocalDateTime createdAt
) {
    public static NoticeListResponseDto from(Notice notice) {
        return NoticeListResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .summary(notice.getSummary()) // 👈 [수정] getPreview() -> getSummary()
                .originalUrl(notice.getOriginalUrl()) // 👈 [추가]
                .createdAt(notice.getCreatedAt())
                .build();
    }
}