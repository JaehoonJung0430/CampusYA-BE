package com.campusya.repository.board;

import com.campusya.domain.board.Board;
import com.campusya.domain.enums.BoardType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BoardRepository extends JpaRepository<Board, Long> {
    
    // 1. [기존] 캠퍼스별 게시판 목록 (단순 ID순)
    List<Board> findAllByCampusIdOrderByIdAsc(Long campusId);

    // 2. [신규] 게시판 검색 (이름 포함) - 캠퍼스 내에서
    List<Board> findAllByCampusIdAndNameContainingIgnoreCase(Long campusId, String name);

    // 3. [신규] Auto-Pin용 조회 메서드들
    
    // Type으로 조회 (ESSENTIAL 등)
    List<Board> findAllByCampusIdAndType(Long campusId, BoardType type);

    // Type + TargetId로 조회 (MAJOR + '컴퓨터공학과', GRADE + '1' 등)
    List<Board> findAllByCampusIdAndTypeAndTargetId(Long campusId, BoardType type, String targetId);
}