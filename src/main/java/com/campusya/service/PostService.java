package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PostService {
    Page<PostListResponseDto> getPostsByBoard(Long boardId, Pageable pageable);
}