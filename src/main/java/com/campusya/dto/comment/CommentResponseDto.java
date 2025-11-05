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

    // 2. [수정] 평평한 리스트용 'from' 메소드 (getMyComments 등에서 사용)
    public static CommentResponseDto from(Comment comment) {
        // 이 메소드는 '내가 쓴 댓글' 목록에서만 사용됩니다.
        // '내가 쓴 댓글' 목록에서는 익명 번호 구분이 중요하지 않으므로,
        // (혹은 작성자 본인이므로) '익명'으로만 표시해도 무방합니다.
        
        // 만약 '내가 쓴 댓글'에서도 '익명 (작성자)' / '익명 1' 구분이 필요하다면,
        // UserService -> getMyComments에서도 맵을 생성해서 이 DTO로 넘겨줘야 합니다.
        // (MVP에서는 이 정도면 충분해 보입니다.)
        if (comment.getIsAnonymous()) {
            return from(comment, new ArrayList<>(), -1L, Map.of()); // -1L (작성자 아님), 빈 맵
        } else {
            return from(comment, new ArrayList<>(), comment.getUser().getId(), Map.of());
        }
    }
}