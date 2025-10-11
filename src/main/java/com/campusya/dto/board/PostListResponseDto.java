package com.campusya.dto.board;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record PostListResponseDto(
        Long postId,
        String title,
        String preview,
        String authorNickname,
        String authorProfileImageUrl,
        int likeCount,
        int commentCount,
        boolean isAnonymous,
        LocalDateTime createdAt
) {
    public static PostListResponseDto from(Post post) {
        String content = post.getContent().replaceAll("\\s+", " ").trim();
        String preview = content.length() > 50 ? content.substring(0, 50) + "..." : content;

        String nickname;
        String profileImageUrl;

        if (post.getIsAnonymous()) {
            nickname = "익명";
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
            User author = post.getUser();
            nickname = author.getNickname();
            profileImageUrl = author.getProfileImageUrl();
        }

        return PostListResponseDto.builder()
                .postId(post.getId())
                .title(post.getTitle())
                .preview(preview)
                .authorNickname(nickname) 
                .authorProfileImageUrl(profileImageUrl) 
                .likeCount(post.getLikeCount())
                .commentCount(post.getCommentCount()) 
                .isAnonymous(post.getIsAnonymous())
                .createdAt(post.getCreatedAt())
                .build();
    }
}