package com.campusya.dto.notice;

import com.campusya.domain.notice.Notice;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record NoticeDetailResponseDto(
        Long noticeId,
        String title,
        String content,
        String originalUrl,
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