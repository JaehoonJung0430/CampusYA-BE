package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeListResponseDto(
        @Schema(description = "공지사항 고유 ID", example = "1")
        Long noticeId,

        @Schema(description = "공지사항 제목", example = "[공지] 2025학년도 2학기 교내원어민 특강 안내")
        String title,

        @Schema(description = "공지사항 내용 미리보기 (50자)", example = "국제협력본부 국제교류실에서는 2025학년도...")
        String preview,

        @Schema(description = "공지사항 작성일")
        LocalDateTime createdAt
) {
    public static NoticeListResponseDto from(Notice notice) {
        // 모든 줄바꿈(\n), 탭(\t) 등 연속된 공백을 띄어쓰기 한 칸으로 바꿉니다.
        String cleanedContent = notice.getContent().replaceAll("\\s+", " ").trim();

        // 정리된 내용에서 미리보기를 생성합니다.
        String preview = cleanedContent.length() > 50 ? cleanedContent.substring(0, 50) + "..." : cleanedContent;

        return NoticeListResponseDto.builder()
                .noticeId(notice.getId())
                .title(notice.getTitle())
                .preview(preview)
                .createdAt(notice.getCreatedAt())
                .build();
    }
}