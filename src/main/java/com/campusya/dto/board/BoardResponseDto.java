package com.campusya.dto.board;

import com.campusya.domain.board.Board;
import lombok.Builder;

@Builder
public record BoardResponseDto(
        Long boardId,
        String name
) {
    public static BoardResponseDto from(Board board) {
        return BoardResponseDto.builder()
                .boardId(board.getId())
                .name(board.getName())
                .build();
    }
}