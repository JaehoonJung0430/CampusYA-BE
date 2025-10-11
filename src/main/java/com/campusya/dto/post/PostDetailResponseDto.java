package com.campusya.dto.post;

import com.campusya.domain.board.post.Post;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.domain.user.User;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record PostDetailResponseDto(
        Long postId,
        String title,
        String content,
        String authorNickname,
        String authorProfileImageUrl,
        int likeCount,
        boolean isAnonymous,
        List<CommentResponseDto> comments, // 👈 댓글 목록 필드 추가
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    // from 메소드는 Service에서 로직을 처리할 것이므로 일단 그대로 둡니다.
    public static PostDetailResponseDto from(Post post, List<CommentResponseDto> comments) {
        String nickname;
        String profileImageUrl;

        if (post.getIsAnonymous()) {
            nickname = "익명";
            profileImageUrl = com.campusya.domain.user.User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
            com.campusya.domain.user.User author = post.getUser();
            nickname = author.getNickname();
            profileImageUrl = author.getProfileImageUrl();
        }

        return PostDetailResponseDto.builder()
                .postId(post.getId())
                .title(post.getTitle())
                .content(post.getContent())
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(post.getLikeCount())
                .isAnonymous(post.getIsAnonymous())
                .comments(comments)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }
}