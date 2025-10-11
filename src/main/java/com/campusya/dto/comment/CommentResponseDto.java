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
        boolean isEdited, // 👈 2. 수정 여부 필드 추가
        List<CommentResponseDto> children,
        LocalDateTime createdAt
) {
    public static CommentResponseDto from(Comment comment, List<CommentResponseDto> children) {
        // 👇 3. '삭제된 댓글' 처리 로직 추가
        if (comment.getIsDeleted()) {
            return CommentResponseDto.builder()
                    .commentId(comment.getId())
                    .content("삭제된 댓글입니다.")
                    .authorNickname("알 수 없음")
                    .authorProfileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .isAnonymous(true)
                    .children(children)
                    .createdAt(comment.getCreatedAt())
                    .build();
        }

        // --- 기존 로직 ---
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
                .isEdited(comment.getIsEdited())
                .children(children)
                .createdAt(comment.getCreatedAt())
                .build();
    }
}