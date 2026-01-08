package com.campusya.repository.board;

import com.campusya.domain.board.Board;
import com.campusya.domain.enums.BoardType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoardRepository extends JpaRepository<Board, Long> {
    
    List<Board> findAllByCampusIdOrderByIdAsc(Long campusId);

    // [수정] 검색 시에도 게시글이 많은 순으로 정렬 (성능을 위해 LEFT JOIN 사용)
    @Query("SELECT b FROM Board b " +
           "LEFT JOIN Post p ON p.board = b AND p.isDeleted = false AND p.isHidden = false " +
           "WHERE b.campus.id = :campusId AND LOWER(b.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
           "GROUP BY b.id " +
           "ORDER BY COUNT(p.id) DESC, b.name ASC")
    List<Board> findByNameContainingOrderByPostCount(@Param("campusId") Long campusId, @Param("name") String name);

    // [신규] 게시글이 많은 순으로 게시판 목록 조회
    @Query("SELECT b FROM Board b " +
           "LEFT JOIN Post p ON p.board = b AND p.isDeleted = false AND p.isHidden = false " +
           "WHERE b.campus.id = :campusId " +
           "GROUP BY b.id " +
           "ORDER BY COUNT(p.id) DESC, b.name ASC")
    List<Board> findAllByCampusIdOrderByPostCountDesc(@Param("campusId") Long campusId);

    List<Board> findAllByCampusIdAndType(Long campusId, BoardType type);
    List<Board> findAllByCampusIdAndTypeAndTargetId(Long campusId, BoardType type, String targetId);
    Optional<Board> findByCampusIdAndTypeAndTargetId(Long campusId, BoardType type, String targetId);
}