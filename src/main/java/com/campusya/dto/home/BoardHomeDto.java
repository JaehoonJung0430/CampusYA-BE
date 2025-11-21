// src/main/java/com/campusya/dto/home/BoardHomeDto.java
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

        @Schema(description = "해당 게시판의 최신글 ID (없으면 null)") // 👈 [추가]
        Long latestPostId
) {
    public static BoardHomeDto from(Board board, Post latestPost) {
        return BoardHomeDto.builder()
                .boardId(board.getId())
                .boardName(board.getName())
                // 최신글이 존재하면 제목과 ID를 넣고, 없으면 null 처리
                .latestPostTitle(latestPost != null ? latestPost.getTitle() : null)
                .latestPostId(latestPost != null ? latestPost.getId() : null) // 👈 [추가] ID 매핑 로직
                .build();
    }
}