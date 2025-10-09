package com.campusya.dto.board;

import com.campusya.domain.board.post.Post;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record PostListResponseDto(
        Long postId,
        String title,
        String preview,
        int likeCount,
        // int commentCount, // 댓글 기능 구현 후 추가 예정
        boolean isAnonymous,
        LocalDateTime createdAt
) {
    public static PostListResponseDto from(Post post) {
        String content = post.getContent();
        String preview = content.length() > 50 ? content.substring(0, 50) + "..." : content;

        return PostListResponseDto.builder()
                .postId(post.getId())
                .title(post.getTitle())
                .preview(preview)
                .likeCount(post.getLikeCount())
                .isAnonymous(post.getIsAnonymous())
                .createdAt(post.getCreatedAt())
                .build();
    }
}