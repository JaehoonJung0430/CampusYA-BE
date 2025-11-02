package com.campusya.dto.post;

import com.campusya.domain.board.post.Post;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.domain.enums.AccountStatus;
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
        int commentCount,
        boolean isAnonymous,
        boolean isEdited,
        List<CommentResponseDto> comments,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static PostDetailResponseDto from(Post post, List<CommentResponseDto> comments) {
        String nickname;
        String profileImageUrl;
        User author = post.getUser();

        if (author.getAccountStatus() == AccountStatus.WITHDRAWN) {
            nickname = "탈퇴한 사용자";
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else if (post.getIsAnonymous()) {
            nickname = "익명";
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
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
                .commentCount(post.getCommentCount())
                .isAnonymous(post.getIsAnonymous())
                .isEdited(post.getIsEdited())
                .comments(comments)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }
}