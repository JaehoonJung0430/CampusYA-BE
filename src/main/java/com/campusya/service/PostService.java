package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.dto.scrap.ScrapResponseDto; // 👈 [추가]
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface PostService {
    
    Page<PostListResponseDto> searchPosts(Long boardId, String query, Pageable pageable);

    PostDetailResponseDto getPostDetail(Long postId);

    PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException;

    PostDetailResponseDto updatePost(Long postId, PostUpdateRequestDto dto);

    void deletePost(Long postId);

    Page<PostListResponseDto> getHotPosts(Pageable pageable);
    
    // 👇 [신규] 게시글 스크랩 토글
    ScrapResponseDto togglePostScrap(Long postId);
}