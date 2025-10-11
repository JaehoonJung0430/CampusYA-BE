package com.campusya.dto.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record CommentResponseDto(
        Long commentId,
        String content,
        String authorNickname,
        String authorProfileImageUrl,
        int likeCount,
        boolean isAnonymous,
        List<CommentResponseDto> children,
        LocalDateTime createdAt
) {
    public static CommentResponseDto from(Comment comment, List<CommentResponseDto> children) {
        String nickname;
        String profileImageUrl;

        if (comment.getIsAnonymous()) {
            nickname = "익명";
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
            User author = comment.getUser();
            nickname = author.getNickname();
            profileImageUrl = author.getProfileImageUrl();
        }

        return CommentResponseDto.builder()
                .commentId(comment.getId())
                .content(comment.getContent())
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(comment.getLikeCount())
                .isAnonymous(comment.getIsAnonymous())
                .children(children)
                .createdAt(comment.getCreatedAt())
                .build();
    }
}