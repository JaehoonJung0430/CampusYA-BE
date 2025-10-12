package com.campusya.service.impl;

import com.campusya.domain.user.User;
import com.campusya.dto.board.BoardResponseDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.BoardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardServiceImpl implements BoardService {

    private final BoardRepository boardRepository;
    private final UserRepository userRepository;

    @Override
    public List<BoardResponseDto> getBoards() {
        // 1. 현재 로그인한 사용자의 이메일 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. 이메일로 User 엔티티 조회
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 3. 사용자의 campusId를 사용하여 해당 캠퍼스의 게시판만 조회
        Long campusId = user.getCampus().getId();
        return boardRepository.findAllByCampusId(campusId)
                .stream()
                .map(BoardResponseDto::from)
                .toList();
    }
}