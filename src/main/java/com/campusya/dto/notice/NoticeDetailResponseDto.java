package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeDetailResponseDto(
        @Schema(description = "공지사항 고유 ID")
        Long noticeId,

        @Schema(description = "공지사항 제목")
        String title,

        @Schema(description = "공지사항 요약 내용") // 👈 '전체 내용' -> '요약 내용'
        String summary, // 👈 [수정] content -> summary

        @Schema(description = "학교 공지사항 원본 URL")
        String originalUrl,

        @Schema(description = "원본 공지사항 게시일")
        LocalDateTime createdAt
) {
    public static NoticeDetailResponseDto from(Notice notice) {
        return NoticeDetailResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .summary(notice.getSummary()) // 👈 [수정] getContent() -> getSummary()
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .build();
    }
}