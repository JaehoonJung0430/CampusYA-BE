package com.campusya.service.impl;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;

    @Override
    public Page<PostListResponseDto> getPostsByBoard(Long boardId, Pageable pageable) {
        // Repository를 사용해 DB에서 Post 엔티티 페이지를 조회
        return postRepository.findAllByBoardIdOrderByCreatedAtDesc(boardId, pageable)
                .map(PostListResponseDto::from); // 각 Post를 PostListResponseDto로 변환
    }
}