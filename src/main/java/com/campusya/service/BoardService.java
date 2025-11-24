// src/main/java/com/campusya/service/BoardService.java
package com.campusya.service;

import com.campusya.dto.board.BoardResponseDto;

import java.util.List;

public interface BoardService {
    // [수정] 검색어(query) 추가
    List<BoardResponseDto> getBoards(String query);
    
    // [신규] 핀 토글
    void toggleBoardPin(Long boardId);
}