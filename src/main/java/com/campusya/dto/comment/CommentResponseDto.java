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
        // 사용자가 삭제했거나(isDeleted) 신고로 숨김처리(isHidden)된 경우 모두 동일하게 처리
        if (comment.getIsDeleted() || comment.getIsHidden()) {
            return CommentResponseDto.builder()
                    .commentId(comment.getId())
                    .content("삭제되거나 숨김 처리된 댓글입니다.") // 👈 문구 변경
                    .authorNickname("알 수 없음")
                    .authorProfileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .isAnonymous(true)
                    .isEdited(false) // 👈 isEdited 필드 추가
                    .children(children) // 👈 대댓글은 그대로 유지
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