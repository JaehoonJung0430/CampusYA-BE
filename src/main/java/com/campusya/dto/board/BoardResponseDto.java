package com.campusya.dto.board;

import com.campusya.domain.board.Board;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record BoardResponseDto(
        @Schema(description = "게시판 고유 ID", example = "1")
        Long boardId,
        
        @Schema(description = "게시판 이름", example = "자유게시판")
        String name
) {
    public static BoardResponseDto from(Board board) {
        return BoardResponseDto.builder()
                .boardId(board.getId())
                .name(board.getName())
                .build();
    }
}