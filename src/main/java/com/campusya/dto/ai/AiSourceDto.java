package com.campusya.dto.ai;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.enums.AiSourceType; // 👈 [수정]
import com.campusya.domain.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record AiSourceDto(
        @Schema(description = "원본 콘텐츠의 타입", example = "POST")
        AiSourceType sourceType, // 👈 [수정] 필드명 및 타입 변경

        @Schema(description = "원본 콘텐츠의 고유 ID", example = "101")
        Long targetId,

        @Schema(description = "원본 콘텐츠의 제목", example = "교환학생 후기입니다.")
        String title,

        @Schema(description = "원본 콘텐츠로 바로 이동할 수 있는 URL") // 👈 [추가]
        String originalUrl
) {
    public static AiSourceDto from(Post post) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.POST)
                .targetId(post.getId())
                .title(post.getTitle())
                .originalUrl(null) // 👈 [추가] (게시글은 원본 URL이 없음)
                .build();
    }

    public static AiSourceDto from(Notice notice) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.NOTICE)
                .targetId(notice.getId())
                .title(notice.getTitle())
                .originalUrl(notice.getOriginalUrl()) // 👈 [추가]
                .build();
    }
}