// src/main/java/com/campusya/service/impl/BoardServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.user.User;
import com.campusya.dto.board.BoardResponseDto;
import com.campusya.repository.board.BoardPinRepository;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.BoardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardServiceImpl implements BoardService {

    private final BoardRepository boardRepository;
    private final BoardPinRepository boardPinRepository; // 👈 [추가]
    private final UserRepository userRepository;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public List<BoardResponseDto> getBoards(String query) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // 1. 게시판 목록 조회 (검색 or 전체)
        List<Board> boards;
        if (query != null && !query.isBlank()) {
            // 이름 검색 (Repository에 메서드 필요)
            boards = boardRepository.findAllByCampusIdAndNameContainingIgnoreCase(campusId, query);
        } else {
            // 전체 조회
            boards = boardRepository.findAllByCampusIdOrderByIdAsc(campusId);
        }

        // 2. [최적화] 내가 핀한 게시판 ID 목록을 한 번에 가져옴 (N+1 방지)
        // List -> Set으로 변환하여 검색 속도 O(1) 확보
        Set<Long> pinnedBoardIds = boardPinRepository.findAllByUserOrderByPinOrderAsc(user)
                .stream()
                .map(pin -> pin.getBoard().getId())
                .collect(Collectors.toSet());

        // 3. DTO 변환 시 isPinned 주입
        return boards.stream()
                .map(board -> {
                    boolean isPinned = pinnedBoardIds.contains(board.getId());
                    return BoardResponseDto.from(board, isPinned);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void toggleBoardPin(Long boardId) {
        User user = getCurrentUser();
        
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

        // [보안] 타 캠퍼스 게시판 핀 차단
        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시판은 고정할 수 없습니다.");
        }

        Optional<BoardPin> existingPin = boardPinRepository.findByBoardAndUser(board, user);

        if (existingPin.isPresent()) {
            // 이미 고정됨 -> 해제
            boardPinRepository.delete(existingPin.get());
        } else {
            // 고정 안됨 -> 추가
            BoardPin newPin = BoardPin.builder()
                    .board(board)
                    .user(user)
                    .pinOrder(0) // (추후 정렬 순서 로직 필요 시 수정)
                    .build();
            boardPinRepository.save(newPin);
        }
    }
}