// src/main/java/com/campusya/service/BoardService.java
package com.campusya.service;

import com.campusya.dto.board.BoardListResponseDto; // 👈 변경
import com.campusya.dto.board.BoardResponseDto;

import java.util.List;

public interface BoardService {
    // [수정] 반환 타입 변경 (가벼운 DTO)
    List<BoardListResponseDto> getBoards(String query);
    
    // [신규] 상세 조회 (템플릿 포함)
    BoardResponseDto getBoardDetail(Long boardId);
    
    void toggleBoardPin(Long boardId);
}