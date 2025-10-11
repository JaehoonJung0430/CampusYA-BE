package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;

public interface PostService {
    Page<PostListResponseDto> getPostsByBoard(Long boardId, Pageable pageable);
    PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto);
}