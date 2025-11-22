// src/main/java/com/campusya/controller/PostController.java
package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Tag(name = "Post", description = "게시글(커뮤니티) API")
@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    // [기존] 게시판별 조회
    @Operation(summary = "게시판별 게시글 목록 조회",
               description = "특정 게시판(boardId)의 게시글 목록을 조회합니다. `query` 파라미터로 제목 검색이 가능합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @PathVariable Long boardId,
            @RequestParam(required = false) String query,
            @ParameterObject Pageable pageable) {
        
        // boardId가 있으므로 첫 번째 인자에 전달
        Page<PostListResponseDto> posts = postService.searchPosts(boardId, query, pageable);
        return ResponseEntity.ok(posts);
    }

    // [신규] 전체 게시글 조회 (통합 검색)
    @Operation(summary = "전체 게시글 목록 조회 (통합 검색)",
               description = "**[신규]** 모든 게시판을 대상으로 게시글을 조회합니다.\n" +
                             "- `query`가 있으면: 제목+내용 통합 검색\n" +
                             "- `query`가 없으면: 전체 최신글 조회")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/posts")
    public ResponseEntity<Page<PostListResponseDto>> getAllPosts(
            @RequestParam(required = false) String query,
            @ParameterObject Pageable pageable) {
        
        // boardId 자리에 null을 전달하여 전체 검색임을 알림
        Page<PostListResponseDto> posts = postService.searchPosts(null, query, pageable);
        return ResponseEntity.ok(posts);
    }

    // ... (getPostDetail, createPost, updatePost, deletePost, getHotPosts 등 기존 메서드는 그대로 유지) ...
    
    @Operation(summary = "게시글 상세 조회", description = "특정 게시글(postId)의 상세 내용을 조회합니다.")
    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> getPostDetail(@PathVariable Long postId) {
        PostDetailResponseDto response = postService.getPostDetail(postId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "게시글 작성 (이미지 포함)", description = "특정 게시판(boardId)에 새 게시글을 작성합니다.")
    @PostMapping(value = "/boards/{boardId}/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostCreateResponseDto> createPost(
            @PathVariable Long boardId,
            @RequestPart("dto") @Validated PostCreateRequestDto dto,
            @RequestPart(value = "images", required = false) List<MultipartFile> images
    ) throws IOException {
        PostCreateResponseDto response = postService.createPost(boardId, dto, images);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "게시글 수정", description = "본인이 작성한 게시글을 수정합니다.")
    @PatchMapping("/posts/{postId}")
    public ResponseEntity<Void> updatePost(
            @PathVariable Long postId,
            @RequestBody @Validated PostUpdateRequestDto dto) {
        postService.updatePost(postId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "게시글 삭제", description = "본인이 작성한 게시글을 삭제합니다.")
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePost(postId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "인기글 목록 조회", description = "좋아요 10개 이상인 게시글을 조회합니다.")
    @GetMapping("/posts/hot")
    public ResponseEntity<Page<PostListResponseDto>> getHotPosts(@ParameterObject Pageable pageable) {
        Page<PostListResponseDto> posts = postService.getHotPosts(pageable);
        return ResponseEntity.ok(posts);
    }
}