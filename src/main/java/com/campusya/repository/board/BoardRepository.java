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

    // 다중 타입 필터링(types) 추가 및 MAJOR 타입 최하단 정렬 로직 적용 (검색 모드)
    // 설명: b.type이 MAJOR이면 1을 반환하여 후순위로 밀어내고, 나머지는 0을 반환하여 선순위로 정렬한 뒤 postCount로 정렬합니다.
    @Query("SELECT b FROM Board b " +
           "WHERE b.campus.id = :campusId " +
           "AND LOWER(b.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
           "AND b.type IN :types " +
           "ORDER BY CASE WHEN b.type = com.campusya.domain.enums.BoardType.MAJOR THEN 1 ELSE 0 END ASC, " +
           "b.postCount DESC, b.name ASC")
    List<Board> findByNameContainingAndTypesOrderByCustomSort(
            @Param("campusId") Long campusId, 
            @Param("name") String name, 
            @Param("types") List<BoardType> types);

    // 다중 타입 필터링(types) 추가 및 MAJOR 타입 최하단 정렬 로직 적용 (전체/필터 조회 모드)
    @Query("SELECT b FROM Board b " +
           "WHERE b.campus.id = :campusId " +
           "AND b.type IN :types " +
           "ORDER BY CASE WHEN b.type = com.campusya.domain.enums.BoardType.MAJOR THEN 1 ELSE 0 END ASC, " +
           "b.postCount DESC, b.name ASC")
    List<Board> findAllByCampusIdAndTypesOrderByCustomSort(
            @Param("campusId") Long campusId,
            @Param("types") List<BoardType> types);

    List<Board> findAllByCampusIdAndType(Long campusId, BoardType type);
    List<Board> findAllByCampusIdAndTypeAndTargetId(Long campusId, BoardType type, String targetId);
    Optional<Board> findByCampusIdAndTypeAndTargetId(Long campusId, BoardType type, String targetId);
}