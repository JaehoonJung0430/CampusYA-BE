package com.campusya.dto.board;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record PostListResponseDto(
        @Schema(description = "게시글 고유 ID")
        Long postId,

        @Schema(description = "게시판 고유 ID") // 👈 [추가]
        Long boardId,

        @Schema(description = "게시판 이름", example = "자유게시판") // 👈 [추가]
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
        
        @Schema(description = "생성 일시")
        LocalDateTime createdAt
) {
    public static PostListResponseDto from(Post post) {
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

        return PostListResponseDto.builder()
                .postId(post.getId())
                .boardId(post.getBoard().getId()) // 👈 [추가]
                .boardName(post.getBoard().getName()) // 👈 [추가]
                .title(post.getTitle())
                .preview(preview)
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(post.getLikeCount())
                .commentCount(post.getCommentCount())
                .isAnonymous(post.getIsAnonymous())
                .createdAt(post.getCreatedAt())
                .build();
    }
}