package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeDetailResponseDto(
        @Schema(description = "공지사항 고유 ID", example = "1")
        Long noticeId,

        @Schema(description = "공지사항 제목", example = "[공지] 2025학년도 2학기 교내원어민 특강 안내")
        String title,

        @Schema(description = "공지사항 전체 내용 (HTML 또는 텍스트)")
        String content,

        @Schema(description = "학교 공지사항 원본 URL", example = "https://www.hongik.ac.kr/...")
        String originalUrl,

        @Schema(description = "공지사항 작성일")
        LocalDateTime createdAt
) {
    public static NoticeDetailResponseDto from(Notice notice) {
        return NoticeDetailResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .content(notice.getContent())
                .originalUrl(notice.getOriginalUrl())
                .createdAt(notice.getCreatedAt())
                .build();
    }
}