package com.campusya.dto.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Builder
public record CommentResponseDto(
        @Schema(description = "댓글 고유 ID") Long commentId,
        @Schema(description = "댓글이 달린 원본 게시글의 ID") Long postId,
        @Schema(description = "댓글이 달린 원본 게시글의 제목") String postTitle,
        @Schema(description = "원본 게시판 ID") Long boardId,
        @Schema(description = "원본 게시판 이름", example = "자유게시판") String boardName,
        @Schema(description = "댓글 내용") String content,
        @Schema(description = "작성자 닉네임") String authorNickname,
        @Schema(description = "작성자 프로필 이미지 URL") String authorProfileImageUrl,
        @Schema(description = "좋아요 수") int likeCount,
        
        @Schema(description = "현재 로그인한 유저가 좋아요를 눌렀는지 여부") 
        boolean isLiked,

        @Schema(description = "현재 로그인한 유저가 작성한 댓글인지 여부") 
        boolean isMine,

        @Schema(description = "익명 여부") boolean isAnonymous,
        @Schema(description = "수정 여부") boolean isEdited,

        @Schema(description = "(대댓글인 경우) 부모 댓글 작성자의 닉네임. 없으면 null") 
        String parentAuthorNickname,

        @Schema(description = "대댓글 목록") List<CommentResponseDto> children,
        @Schema(description = "생성 일시") LocalDateTime createdAt
) {
    // 1. [메인] 게시글 상세 조회용 from (인자 7개)
    public static CommentResponseDto from(Comment comment, 
                                          List<CommentResponseDto> children, 
                                          Long postAuthorId, 
                                          Map<Long, Integer> anonymousUserMap,
                                          User currentUser, 
                                          Set<Long> likedCommentIds,
                                          String parentAuthorNickname // 👈 7번째 인자
    ) {
        boolean isMine = currentUser != null && comment.getUser().getId().equals(currentUser.getId());
        boolean isLiked = likedCommentIds != null && likedCommentIds.contains(comment.getId());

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
                    .isMine(isMine)
                    .isLiked(false)
                    .parentAuthorNickname(null)
                    .children(children)
                    .createdAt(comment.getCreatedAt())
                    .build();
        }

        String nickname;
        String profileImageUrl;
        if (comment.getIsAnonymous()) {
            if (comment.getUser().getId().equals(postAuthorId)) {
                nickname = "익명 (작성자)";
            } else {
                Integer number = anonymousUserMap.get(comment.getUser().getId());
                nickname = (number != null) ? "익명 " + number : "익명";
            }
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
                .isMine(isMine)
                .isLiked(isLiked)
                .parentAuthorNickname(parentAuthorNickname)
                .children(children)
                .createdAt(comment.getCreatedAt())
                .build();
    }

    // 2. '내 댓글 목록'용 from
    public static CommentResponseDto from(Comment comment) {
        // 👇 [수정] 7번째 인자로 null을 전달하여 컴파일 에러 해결
        return from(comment, new ArrayList<>(), -1L, Map.of(), comment.getUser(), Set.of(), null);
    }
}