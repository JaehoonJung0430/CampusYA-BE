package com.campusya.dto.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
    public static CommentResponseDto from(Comment comment, List<CommentResponseDto> children, Long postAuthorId, Map<Long, Integer> anonymousUserMap) {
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
            if (comment.getUser().getId().equals(postAuthorId)) {
                // 1. 게시글 작성자인 경우
                nickname = "익명 (작성자)";
            } else {
                // 2. 방명록(맵)에서 익명 번호 조회
                Integer number = anonymousUserMap.get(comment.getUser().getId());
                if (number != null) {
                    nickname = "익명 " + number;
                } else {
                    // 3. [방어 코드] 맵에 없는 경우 (기존 익명 댓글)
                    nickname = "익명"; 
                }
            }
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
            // 실명 댓글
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
                .authorNickname(nickname) // 👈 [수정] 최종 닉네임 적용
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(comment.getLikeCount())
                .isAnonymous(comment.getIsAnonymous())
                .isEdited(comment.getIsEdited())
                .children(children)
                .createdAt(comment.getCreatedAt())
                .build();
    }

    // 2. [수정] 평평한 리스트용 'from' 메소드 (getMyComments 등 '내 활동' 페이지용)
    public static CommentResponseDto from(Comment comment) {
        
        if (comment.getIsDeleted() || comment.getIsHidden()) {
            // 1. 삭제된 댓글
            return CommentResponseDto.builder()
                    .commentId(comment.getId())
                    .postId(comment.getPost().getId())
                    .postTitle(comment.getPost().getTitle()) 
                    .boardId(comment.getPost().getBoard().getId())
                    .boardName(comment.getPost().getBoard().getName())
                    .content("삭제되거나 숨김 처리된 댓글입니다.")
                    .authorNickname("알 수 없음")
                    .authorProfileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .isAnonymous(true)
                    .isEdited(false)
                    .children(new ArrayList<>())
                    .createdAt(comment.getCreatedAt())
                    .build();
        }

        // 2. '내 활동' 페이지이므로, '나'는 항상 작성자(author)입니다.
        User author = comment.getUser();
        String nickname;
        String profileImageUrl;

        if (comment.getIsAnonymous()) {
            // 3. 내가 '익명'으로 쓴 댓글
            
            // [JPA N+1 주의] 
            // UserService의 getMyComments에서 Comment 조회 시 'fetch join p.post.author'가 필요할 수 있습니다.
            
            // 
            // 👈 [수정] .getAuthor() -> .getUser()
            boolean isPostAuthor = comment.getUser().getId().equals(comment.getPost().getUser().getId()); 
            //
            
            if (isPostAuthor) {
                nickname = "익명 (작성자)";
            } else {
                nickname = "익명"; 
            }
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;

        } else {
            // 4. 내가 '실명'으로 쓴 댓글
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
                .children(new ArrayList<>())
                .createdAt(comment.getCreatedAt())
                .build();
    }
}