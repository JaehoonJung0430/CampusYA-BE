package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.user.User;
import com.campusya.dto.board.BoardListResponseDto; // 👈 [필수] Import 추가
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
    private final BoardPinRepository boardPinRepository;
    private final UserRepository userRepository;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public List<BoardListResponseDto> getBoards(String query) {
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
        Set<Long> pinnedBoardIds = boardPinRepository.findAllByUserOrderByPinOrderAsc(user)
                .stream()
                .map(pin -> pin.getBoard().getId())
                .collect(Collectors.toSet());

        // 3. DTO 변환 시 isPinned 주입
        return boards.stream()
                .map(board -> {
                    boolean isPinned = pinnedBoardIds.contains(board.getId());
                    return BoardListResponseDto.from(board, isPinned);
                })
                .collect(Collectors.toList());
    }
    
    @Override
    public BoardResponseDto getBoardDetail(Long boardId) {
        User user = getCurrentUser();
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

        // [보안] 타 캠퍼스 게시판 조회 차단
        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시판에 접근할 수 없습니다.");
        }

        boolean isPinned = boardPinRepository.existsByBoardAndUser(board, user);
        
        // 상세 조회이므로 템플릿이 포함된 BoardResponseDto 반환
        return BoardResponseDto.from(board, isPinned);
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
                    .pinOrder(0) 
                    .build();
            boardPinRepository.save(newPin);
        }
    }
}