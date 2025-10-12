package com.campusya.service;

import com.campusya.dto.board.BoardResponseDto;

import java.util.List;

public interface BoardService {
    List<BoardResponseDto> getBoards();
}