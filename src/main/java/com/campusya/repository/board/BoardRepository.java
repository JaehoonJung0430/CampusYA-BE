package com.campusya.repository.board;

import com.campusya.domain.board.Board;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BoardRepository extends JpaRepository<Board, Long> {
    // 특정 캠퍼스 ID에 속한 모든 게시판을 조회
    List<Board> findAllByCampusId(Long campusId);

    List<Board> findAllByCampusIdOrderByIdAsc(Long campusId);
}