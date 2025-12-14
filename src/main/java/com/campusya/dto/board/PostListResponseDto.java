package com.campusya.dto.board;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Comparator;

@Builder
public record PostListResponseDto(
        @Schema(description = "게시글 고유 ID") Long postId,
        @Schema(description = "게시판 고유 ID") Long boardId,
        @Schema(description = "게시판 이름") String boardName,
        @Schema(description = "게시글 제목") String title,
        @Schema(description = "내용 미리보기") String preview,
        @Schema(description = "작성자 닉네임") String authorNickname,
        @Schema(description = "작성자 프로필 이미지 URL") String authorProfileImageUrl,
        @Schema(description = "좋아요 수") int likeCount,
        @Schema(description = "댓글 수") int commentCount,
        @Schema(description = "스크랩 수") int scrapCount,
        @Schema(description = "익명 여부") boolean isAnonymous,
        @Schema(description = "썸네일 이미지 URL") String thumbnailUrl,
        @Schema(description = "생성 일시") LocalDateTime createdAt,
        @Schema(description = "내가 좋아요 눌렀는지 여부") boolean isLiked,       // 👈 추가
        @Schema(description = "내가 스크랩했는지 여부") boolean isScrapped     // 👈 추가
) {
    // 🔹 [수정] from 메서드에 상태값(isLiked, isScrapped) 파라미터 추가
    public static PostListResponseDto from(Post post, boolean isLiked, boolean isScrapped) {
        String cleanedContent = post.getContent().replaceAll("\\s+", " ").trim();
        String preview = cleanedContent.length() > 50 ? cleanedContent.substring(0, 50) + "..." : cleanedContent;

        String nickname;
        String profileImageUrl;
        if (post.getIsAnonymous()) {
            nickname = "익명";
            profileImageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        } else {
            User author = post.getUser();
            nickname = author.getNickname();
            profileImageUrl = author.getProfileImageUrl();
        }

        String thumbnailUrl = null;
        if (post.getImages() != null && !post.getImages().isEmpty()) {
            thumbnailUrl = post.getImages().stream()
                    .sorted(Comparator.comparing(PostImage::getImageOrder))
                    .map(PostImage::getImageUrl)
                    .findFirst().orElse(null);
        }

        return PostListResponseDto.builder()
                .postId(post.getId())
                .boardId(post.getBoard().getId())
                .boardName(post.getBoard().getName())
                .title(post.getTitle())
                .preview(preview)
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(post.getLikeCount() != null ? post.getLikeCount() : 0)
                .commentCount(post.getCommentCount() != null ? post.getCommentCount() : 0)
                .scrapCount(post.getScrapCount() != null ? post.getScrapCount() : 0)
                .isAnonymous(post.getIsAnonymous())
                .thumbnailUrl(thumbnailUrl)
                .createdAt(post.getCreatedAt())
                .isLiked(isLiked)         // 👈 매핑
                .isScrapped(isScrapped)   // 👈 매핑
                .build();
    }
}