package com.campusya.service;

import com.campusya.dto.board.BoardListResponseDto;
import com.campusya.dto.board.BoardResponseDto;
import com.campusya.domain.enums.BoardType;

import java.util.List;

public interface BoardService {
    /**
     * @param query 검색어
     * @param filter 필터 (all, pinned, unpinned)
     * @param types 게시판 타입 필터링 목록 (null 또는 빈 배열이면 전체)
     * @param limit 반환 개수 제한 (null이면 전체)
     */
    List<BoardListResponseDto> getBoards(String query, String filter, List<BoardType> types, Integer limit);
    
    BoardResponseDto getBoardDetail(Long boardId);
    
    void toggleBoardPin(Long boardId);

    // 👇 [추가] V2 통합 (로그인/비로그인 겸용) 게시판 목록 조회
    List<BoardListResponseDto> getBoardsV2(Long campusId, String query, String filter, List<BoardType> types, Integer limit);
}