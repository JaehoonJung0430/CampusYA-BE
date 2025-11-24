package com.campusya.dto.board;

import com.campusya.domain.board.Board;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record BoardListResponseDto(
        @Schema(description = "게시판 고유 ID")
        Long boardId,

        @Schema(description = "게시판 이름")
        String name,

        @Schema(description = "게시판 설명")
        String description, // 👈 설명은 가벼우니까 유지

        @Schema(description = "현재 유저가 핀(고정) 했는지 여부")
        boolean isPinned
) {
    public static BoardListResponseDto from(Board board, boolean isPinned) {
        return BoardListResponseDto.builder()
                .boardId(board.getId())
                .name(board.getName())
                .description(board.getDescription())
                .isPinned(isPinned)
                .build();
    }
}