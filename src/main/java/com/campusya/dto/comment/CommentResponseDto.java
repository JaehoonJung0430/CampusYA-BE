package com.campusya.dto.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Builder
public record CommentResponseDto(
        @Schema(description = "댓글 고유 ID")
        Long commentId,
        @Schema(description = "댓글이 달린 원본 게시글의 ID")
        Long postId,
        @Schema(description = "댓글이 달린 원본 게시글의 제목")
        String postTitle,
        @Schema(description = "원본 게시판 ID")
        Long boardId,
        @Schema(description = "원본 게시판 이름", example = "자유게시판")
        String boardName,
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
        @Schema(description = "대댓글 목록 (게시글 상세 조회 API에서만 사용됨)") // 👈 설명 수정
        List<CommentResponseDto> children,
        @Schema(description = "생성 일시")
        LocalDateTime createdAt
) {
    // 1. [기존] 대댓글 계층 구조용 'from' 메소드 (수정 불필요)
    public static CommentResponseDto from(Comment comment, List<CommentResponseDto> children) {
        if (comment.getIsDeleted() || comment.getIsHidden()) {
            return CommentResponseDto.builder()
                    .commentId(comment.getId())
                    .postId(comment.getPost().getId())
                    .postTitle("원본 게시글")
                    .boardId(comment.getPost().getBoard().getId())
                    .boardName(comment.getPost().getBoard().getName())
                    .content("삭제되거나 숨김 처리된 댓글입니다.")
                    .authorNickname("알 수 없음")
                    .authorProfileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .isAnonymous(true)
                    .isEdited(false)
                    .children(children) // 👈 계층 구조 (대댓글)
                    .createdAt(comment.getCreatedAt())
                    .build();
        }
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
                .postId(comment.getPost().getId())
                .postTitle(comment.getPost().getTitle())
                .boardId(comment.getPost().getBoard().getId())
                .boardName(comment.getPost().getBoard().getName())
                .content(comment.getContent())
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(comment.getLikeCount())
                .isAnonymous(comment.getIsAnonymous())
                .isEdited(comment.getIsEdited())
                .children(children) // 👈 계층 구조 (대댓글)
                .createdAt(comment.getCreatedAt())
                .build();
    }

    // 2. [수정] 평평한 리스트용 'from' 메소드 (getMyComments 등에서 사용)
    public static CommentResponseDto from(Comment comment) {
        // 👇 children에 빈 리스트(new ArrayList<>())를 전달하여,
        //    '삭제/숨김' 처리 로직은 재사용하고 대댓글은 항상 비도록 합니다.
        return from(comment, new ArrayList<>());
    }
}