// src/main/java/com/campusya/dto/post/PostDetailResponseDto.java
package com.campusya.dto.post;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.user.User;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.user.User; 
import lombok.Builder;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Builder
public record PostDetailResponseDto(
        @Schema(description = "게시글 고유 ID")
        Long postId,
        @Schema(description = "게시글 제목")
        String title,
        @Schema(description = "게시글 전체 내용")
        String content,
        @Schema(description = "작성자 닉네임")
        String authorNickname,
        @Schema(description = "작성자 프로필 이미지 URL")
        String authorProfileImageUrl,
        @Schema(description = "좋아요 수")
        int likeCount,
        @Schema(description = "총 댓글 수")
        int commentCount,
        @Schema(description = "익명 여부")
        boolean isAnonymous,
        @Schema(description = "수정 여부")
        boolean isEdited,

        @Schema(description = "게시글에 첨부된 이미지 URL 목록")
        List<String> imageUrls, 

        @Schema(description = "댓글 목록 (계층 구조). **항상 시간 오름차순(createdAt ASC)으로 정렬됩니다.**") // 👈 [수정]
        List<CommentResponseDto> comments,
        
        @Schema(description = "생성 일시")
        LocalDateTime createdAt,
        @Schema(description = "최종 수정 일시")
        LocalDateTime updatedAt
) {
    public static PostDetailResponseDto from(Post post, List<CommentResponseDto> comments) {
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

        List<String> imageUrls = post.getImages().stream()
                .sorted(Comparator.comparing(PostImage::getImageOrder)) // 이미지 순서대로 정렬
                .map(PostImage::getImageUrl)
                .collect(Collectors.toList());

        return PostDetailResponseDto.builder()
                .postId(post.getId())
                .title(post.getTitle())
                .content(post.getContent())
                .authorNickname(nickname)
                .authorProfileImageUrl(profileImageUrl)
                .likeCount(post.getLikeCount())
                .commentCount(post.getCommentCount())
                .isAnonymous(post.getIsAnonymous())
                .isEdited(post.getIsEdited())
                .imageUrls(imageUrls)
                .comments(comments)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }
}