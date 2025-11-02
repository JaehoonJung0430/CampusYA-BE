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
        String title
) {
    // Post 객체를 AiSourceDto로 변환
    public static AiSourceDto from(Post post) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.POST) // 👈 [수정]
                .targetId(post.getId())
                .title(post.getTitle())
                .build();
    }

    // Notice 객체를 AiSourceDto로 변환
    public static AiSourceDto from(Notice notice) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.NOTICE) // 👈 [수정]
                .targetId(notice.getId())
                .title(notice.getTitle())
                .build();
    }
}