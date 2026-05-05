package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.enums.BoardType;
import com.campusya.domain.user.User;
import com.campusya.dto.board.BoardListResponseDto;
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
import java.util.stream.Stream;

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
    public List<BoardListResponseDto> getBoards(String query, String filter, List<BoardType> types, Integer limit) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // types가 null이거나 비어있을 경우, JPA IN 절 에러 방지를 위해 전체 Enum 타입을 할당
        List<BoardType> targetTypes = (types == null || types.isEmpty())
                ? List.of(BoardType.values())
                : types;

        // 1. 내가 핀한 게시판 ID 목록 미리 조회 (isPinned 마킹용)
        Set<Long> pinnedBoardIds = boardPinRepository.findAllByUserOrderByPinOrderAsc(user)
                .stream()
                .map(pin -> pin.getBoard().getId())
                .collect(Collectors.toSet());

        List<Board> targetBoards;

        // 2. 검색 모드
        if (query != null && !query.isBlank()) {
            // [수정] 새로운 Repository 메서드 호출
            targetBoards = boardRepository.findByNameContainingAndTypesOrderByCustomSort(campusId, query, targetTypes);
        } 
        // 3. 필터 모드 (all, pinned, unpinned)
        else {
            if ("pinned".equalsIgnoreCase(filter)) {
                // 고정된 게시판만 조회 + [신규] 타입 필터링 적용 (Java Stream 필터 사용)
                targetBoards = boardPinRepository.findAllByUserOrderByPinOrderAsc(user).stream()
                        .map(BoardPin::getBoard)
                        .filter(b -> targetTypes.contains(b.getType()))
                        .toList();
            } else if ("unpinned".equalsIgnoreCase(filter)) {
                // 고정 안 된 게시판만 + [수정] 다중 타입 및 MAJOR 최하단 정렬 로직 적용
                targetBoards = boardRepository.findAllByCampusIdAndTypesOrderByCustomSort(campusId, targetTypes).stream()
                        .filter(b -> !pinnedBoardIds.contains(b.getId()))
                        .toList();
            } else {
                // 기본: 전체 게시판 + [수정] 다중 타입 및 MAJOR 최하단 정렬 로직 적용
                targetBoards = boardRepository.findAllByCampusIdAndTypesOrderByCustomSort(campusId, targetTypes);
            }
        }

        // 4. DTO 변환 및 Limit 적용
        Stream<Board> boardStream = targetBoards.stream();
        if (limit != null && limit > 0) {
            boardStream = boardStream.limit(limit);
        }

        return boardStream
                .map(board -> BoardListResponseDto.from(board, pinnedBoardIds.contains(board.getId())))
                .collect(Collectors.toList());
    }
    
    @Override
    public BoardResponseDto getBoardDetail(Long boardId) {
        User user = getCurrentUser();
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시판에 접근할 수 없습니다.");
        }

        boolean isPinned = boardPinRepository.existsByBoardAndUser(board, user);
        return BoardResponseDto.from(board, isPinned);
    }

    @Override
    @Transactional
    public void toggleBoardPin(Long boardId) {
        User user = getCurrentUser();
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시판은 고정할 수 없습니다.");
        }

        Optional<BoardPin> existingPin = boardPinRepository.findByBoardAndUser(board, user);

        if (existingPin.isPresent()) {
            boardPinRepository.delete(existingPin.get());
        } else {
            BoardPin newPin = BoardPin.builder()
                    .board(board)
                    .user(user)
                    .pinOrder(0) 
                    .build();
            boardPinRepository.save(newPin);
        }
    }
}