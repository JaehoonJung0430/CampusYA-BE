package com.campusya.dto.board;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Map;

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
        @Schema(description = "내가 좋아요 눌렀는지 여부") boolean isLiked,
        @Schema(description = "내가 스크랩했는지 여부") boolean isScrapped,
        @Schema(description = "메타데이터 (JSON)") Map<String, Object> metadata
) {
    // 👇 [신규 추가] JPA Projection용 생성자
    public PostListResponseDto(
            Long postId, Long boardId, String boardName, String title, String content,
            String authorNickname, String authorProfileImageUrl, Boolean isAnonymous,
            Integer likeCount, Integer commentCount, Integer scrapCount,
            LocalDateTime createdAt, String thumbnailUrl
    ) {
        this(
                postId, boardId, boardName, title,
                (content != null && content.replaceAll("\\s+", " ").trim().length() > 50) 
                        ? content.replaceAll("\\s+", " ").trim().substring(0, 50) + "..." 
                        : (content != null ? content.replaceAll("\\s+", " ").trim() : ""),
                Boolean.TRUE.equals(isAnonymous) ? "익명" : authorNickname,
                Boolean.TRUE.equals(isAnonymous) ? User.DEFAULT_PROFILE_IMAGE_URL : authorProfileImageUrl,
                likeCount != null ? likeCount : 0,
                commentCount != null ? commentCount : 0,
                scrapCount != null ? scrapCount : 0,
                Boolean.TRUE.equals(isAnonymous),
                thumbnailUrl,
                createdAt,
                false, // isLiked (Service에서 후처리)
                false, // isScrapped (Service에서 후처리)
                null   // metadata (목록에서는 제외)
        );
    }

    // 👇 [기존 코드 복구] UserServiceImpl 등에서 여전히 사용 중인 기존 from 메서드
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
                .isLiked(isLiked)
                .isScrapped(isScrapped)
                .metadata(post.getMetadata())
                .build();
    }
}