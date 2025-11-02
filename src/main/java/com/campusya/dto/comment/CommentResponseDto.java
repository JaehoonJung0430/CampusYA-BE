package com.campusya.dto.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 Schema 임포트
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Builder
public record CommentResponseDto(
        @Schema(description = "댓글 고유 ID")
        Long commentId,
        
        @Schema(description = "댓글이 달린 원본 게시글의 ID") // 👈 [추가]
        Long postId,

        @Schema(description = "댓글이 달린 원본 게시글의 제목") // 👈 [추가]
        String postTitle,

        @Schema(description = "댓글 내용")
        String content,

        @Schema(description = "작성자 닉네임")
        String authorNickname,

        @Schema(description = "작성자 프로필 이미지 URL")
        String authorProfileImageUrl,

        @Schema(description = "좋아요 수")
        int likeCount,

        @Schema(description = "익명 여부")
        boolean isAnonymous,

        @Schema(description = "수정 여부")
        boolean isEdited,

        @Schema(description = "대댓글 목록 (계층 구조용)")
        List<CommentResponseDto> children,

        @Schema(description = "생성 일시")
        LocalDateTime createdAt
) {
    // 1. [수정] 대댓글 계층 구조용 'from' 메소드
    public static CommentResponseDto from(Comment comment, List<CommentResponseDto> children) {
        
        // '삭제되거나 숨김 처리된 댓글입니다' 처리
        if (comment.getIsDeleted() || comment.getIsHidden()) {
            return CommentResponseDto.builder()
                    .commentId(comment.getId())
                    .postId(comment.getPost().getId()) // 👈 [추가]
                    .postTitle("원본 게시글") // 👈 [추가]
                    .content("삭제되거나 숨김 처리된 댓글입니다.")
                    .authorNickname("알 수 없음")
                    .authorProfileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .isAnonymous(true)
                    .isEdited(false)
                    .children(children)
                    .createdAt(comment.getCreatedAt())
                    .build();
        }

        // 일반 댓글 처리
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
                .postId(comment.getPost().getId()) // 👈 [추가]
                .postTitle(comment.getPost().getTitle()) // 👈 [추가]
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

    // 2. [기존] 평평한 리스트용 'from' 메소드 (수정 없이 재활용됨)
    public static CommentResponseDto from(Comment comment) {
        return from(comment, new ArrayList<>());
    }
}