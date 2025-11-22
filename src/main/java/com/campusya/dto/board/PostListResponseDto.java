// src/main/java/com/campusya/dto/board/PostListResponseDto.java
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
        @Schema(description = "게시글 고유 ID")
        Long postId,

        @Schema(description = "게시판 고유 ID")
        Long boardId,

        @Schema(description = "게시판 이름", example = "자유게시판")
        String boardName,

        @Schema(description = "게시글 제목")
        String title,
        
        @Schema(description = "내용 미리보기")
        String preview,
        
        @Schema(description = "작성자 닉네임")
        String authorNickname,
        
        @Schema(description = "작성자 프로필 이미지 URL")
        String authorProfileImageUrl,
        
        @Schema(description = "좋아요 수")
        int likeCount,
        
        @Schema(description = "댓글 수")
        int commentCount,
        
        @Schema(description = "익명 여부")
        boolean isAnonymous,

        @Schema(description = "썸네일 이미지 URL (이미지가 없으면 null)") // 👈 [추가]
        String thumbnailUrl,
        
        @Schema(description = "생성 일시")
        LocalDateTime createdAt
) {
    public static PostListResponseDto from(Post post) {
        // 1. 내용 미리보기 생성 (줄바꿈 제거 및 길이 제한)
        String cleanedContent = post.getContent().replaceAll("\\s+", " ").trim();
        String preview = cleanedContent.length() > 50 ? cleanedContent.substring(0, 50) + "..." : cleanedContent;

        // 2. 닉네임 및 프로필 처리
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

        // 3. [신규] 썸네일 이미지 추출 (첫 번째 이미지)
        String thumbnailUrl = null;
        if (post.getImages() != null && !post.getImages().isEmpty()) {
            thumbnailUrl = post.getImages().stream()
                    .sorted(Comparator.comparing(PostImage::getImageOrder)) // 순서대로 정렬
                    .map(PostImage::getImageUrl)
                    .findFirst() // 첫 번째만 가져옴
                    .orElse(null);
        }

        // 4. DTO 생성
        return PostListResponseDto.builder()
                .postId(post.getId())
                .boardId(post.getBoard().getId())
                .boardName(post.getBoard().getName())
                .title(post.getTitle())
                .preview(preview)
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                // Null Safety 적용
                .likeCount(post.getLikeCount() != null ? post.getLikeCount() : 0)
                .commentCount(post.getCommentCount() != null ? post.getCommentCount() : 0)
                .isAnonymous(post.getIsAnonymous())
                .thumbnailUrl(thumbnailUrl) // 👈 [추가]
                .createdAt(post.getCreatedAt())
                .build();
    }
}