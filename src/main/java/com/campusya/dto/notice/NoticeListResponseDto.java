package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeListResponseDto(
        Long noticeId,
        String title,
        String preview,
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