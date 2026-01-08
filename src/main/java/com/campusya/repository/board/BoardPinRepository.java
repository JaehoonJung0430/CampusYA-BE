package com.campusya.repository.board;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoardPinRepository extends JpaRepository<BoardPin, Long> {
    
    // [기존] 핀 목록 조회
    List<BoardPin> findAllByUserOrderByPinOrderAsc(User user);

    // [신규 추가] 비동기 스레드에서 Board 엔티티에 접근할 때 'no session' 에러를 방지하기 위해 Fetch Join 사용
    @Query("SELECT bp FROM BoardPin bp JOIN FETCH bp.board WHERE bp.user = :user ORDER BY bp.pinOrder ASC")
    List<BoardPin> findAllByUserWithBoardFetch(@Param("user") User user);

    Optional<BoardPin> findByBoardAndUser(Board board, User user);

    boolean existsByBoardAndUser(Board board, User user);
    
    int countByUser(User user);
}