// src/main/java/com/campusya/service/PostService.java
package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile; // 👈 [중요] 이 import가 꼭 있어야 함

import java.io.IOException; // 👈 [중요] IOException import
import java.util.List;

public interface PostService {
    
    Page<PostListResponseDto> searchPosts(Long boardId, String query, Pageable pageable);

    PostDetailResponseDto getPostDetail(Long postId);

    // 👇 [핵심] 구현체의 시그니처와 100% 동일해야 합니다 (List<MultipartFile>, throws IOException)
    PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException;

    void updatePost(Long postId, PostUpdateRequestDto dto);

    void deletePost(Long postId);

    Page<PostListResponseDto> getHotPosts(Pageable pageable);
}