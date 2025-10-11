package com.campusya.controller;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.campusya.dto.post.PostDetailResponseDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.campusya.dto.post.PostUpdateRequestDto;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @PathVariable Long boardId,
            @ParameterObject Pageable pageable) { // 👈 Spring이 페이지 정보를 자동으로 처리해줍니다.
        
        Page<PostListResponseDto> posts = postService.getPostsByBoard(boardId, pageable);
        return ResponseEntity.ok(posts);
    }

    @PostMapping("/boards/{boardId}/posts")
    public ResponseEntity<PostCreateResponseDto> createPost(
            @PathVariable Long boardId,
            @RequestBody @Validated PostCreateRequestDto dto) {

        PostCreateResponseDto response = postService.createPost(boardId, dto);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> getPostDetail(@PathVariable Long postId) {
        PostDetailResponseDto response = postService.getPostDetail(postId);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/posts/{postId}")
    public ResponseEntity<Void> updatePost(
            @PathVariable Long postId,
            @RequestBody @Validated PostUpdateRequestDto dto) {
        
        postService.updatePost(postId, dto);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePost(postId);
        return ResponseEntity.ok().build();
    }
}