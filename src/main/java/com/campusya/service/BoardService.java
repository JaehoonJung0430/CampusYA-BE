package com.campusya.service;

import com.campusya.dto.board.BoardListResponseDto;
import com.campusya.dto.board.BoardResponseDto;

import java.util.List;

public interface BoardService {
    /**
     * @param query 검색어
     * @param filter 필터 (all, pinned, unpinned)
     * @param limit 반환 개수 제한 (null이면 전체)
     */
    List<BoardListResponseDto> getBoards(String query, String filter, Integer limit);
    
    BoardResponseDto getBoardDetail(Long boardId);
    
    void toggleBoardPin(Long boardId);
}