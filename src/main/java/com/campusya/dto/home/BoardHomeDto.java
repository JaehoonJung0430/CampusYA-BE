package com.campusya.dto.home;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record BoardHomeDto(
        @Schema(description = "게시판 고유 ID")
        Long boardId,

        @Schema(description = "게시판 이름", example = "자유게시판")
        String boardName,

        @Schema(description = "해당 게시판의 최신글 제목 (없으면 null)")
        String latestPostTitle,

        @Schema(description = "해당 게시판의 최신글 ID (없으면 null)")
        Long latestPostId,

        @Schema(description = "현재 유저의 핀(고정) 여부") // 👈 [추가]
        boolean isPinned
) {
    // 🔹 [수정] isPinned 파라미터 추가
    public static BoardHomeDto from(Board board, Post latestPost, boolean isPinned) {
        return BoardHomeDto.builder()
                .boardId(board.getId())
                .boardName(board.getName())
                .latestPostTitle(latestPost != null ? latestPost.getTitle() : null)
                .latestPostId(latestPost != null ? latestPost.getId() : null)
                .isPinned(isPinned) // 👈 [추가]
                .build();
    }
}