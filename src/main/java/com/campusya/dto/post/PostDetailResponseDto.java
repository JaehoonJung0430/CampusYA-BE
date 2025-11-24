package com.campusya.dto.post;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.user.User;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.domain.enums.AccountStatus;
import lombok.Builder;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Builder
public record PostDetailResponseDto(
        @Schema(description = "게시글 ID") Long postId,
        @Schema(description = "게시판 ID") Long boardId,
        @Schema(description = "게시판 이름") String boardName,
        @Schema(description = "제목") String title,
        @Schema(description = "내용") String content,
        @Schema(description = "메타데이터 (JSON)") Map<String, Object> metadata,
        @Schema(description = "작성자 닉네임") String authorNickname,
        @Schema(description = "작성자 프로필") String authorProfileImageUrl,
        @Schema(description = "좋아요 수") int likeCount,
        @Schema(description = "댓글 수") int commentCount,
        @Schema(description = "스크랩 수") int scrapCount, // 👈 [추가]
        @Schema(description = "익명 여부") boolean isAnonymous,
        @Schema(description = "수정 여부") boolean isEdited,
        @Schema(description = "좋아요 여부") boolean isLiked,
        @Schema(description = "스크랩 여부") boolean isScrapped, // 👈 [추가]
        @Schema(description = "내 글 여부") boolean isMine,
        @Schema(description = "이미지 목록") List<String> imageUrls, 
        @Schema(description = "댓글 목록") List<CommentResponseDto> comments,
        @Schema(description = "생성 일시") LocalDateTime createdAt,
        @Schema(description = "수정 일시") LocalDateTime updatedAt
) {
    public static PostDetailResponseDto from(Post post, List<CommentResponseDto> comments, User currentUser, boolean isLiked, boolean isScrapped) {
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

        boolean isMine = currentUser != null && post.getUser().getId().equals(currentUser.getId());

        List<String> imageUrls = post.getImages().stream()
                .sorted(Comparator.comparing(PostImage::getImageOrder))
                .map(PostImage::getImageUrl)
                .collect(Collectors.toList());

        return PostDetailResponseDto.builder()
                .postId(post.getId())
                .boardId(post.getBoard().getId())
                .boardName(post.getBoard().getName())
                .title(post.getTitle())
                .content(post.getContent())
                .metadata(post.getMetadata())
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(post.getLikeCount())
                .commentCount(post.getCommentCount())
                .scrapCount(post.getScrapCount()) // 👈 [추가]
                .isAnonymous(post.getIsAnonymous())
                .isEdited(post.getIsEdited())
                .isLiked(isLiked)
                .isScrapped(isScrapped) // 👈 [추가]
                .isMine(isMine)
                .imageUrls(imageUrls)
                .comments(comments)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }
}