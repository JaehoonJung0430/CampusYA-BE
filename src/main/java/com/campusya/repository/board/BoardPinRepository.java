package com.campusya.repository.board;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoardPinRepository extends JpaRepository<BoardPin, Long> {
    
    // 내 핀 목록 조회 (순서대로) -> MVP에서는 id순이나 생성순, 추후 pinOrder 적용
    List<BoardPin> findAllByUserOrderByPinOrderAsc(User user);

    // 핀 토글용 조회
    Optional<BoardPin> findByBoardAndUser(Board board, User user);

    // 핀 여부 확인
    boolean existsByBoardAndUser(Board board, User user);
    
    // 특정 유저의 핀 갯수 (제한 둘 경우 대비)
    int countByUser(User user);
}