package com.campusya.controller;

import com.campusya.domain.enums.PostSortType;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.dto.scrap.ScrapResponseDto;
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
import org.springframework.data.domain.PageRequest;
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

    // ... (기존 메서드들 생략) ...

    @Operation(summary = "게시판별 게시글 목록 조회", description = "특정 게시판의 게시글 목록을 조회합니다. 정렬 기능을 제공합니다.")
    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @PathVariable Long boardId,
            @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort // 👈 Enum -> String 변경 (유연성 확보)
    ) {
        PostSortType sortType = parseSortType(sort); // 👈 매핑 로직 사용
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        Page<PostListResponseDto> posts = postService.searchPosts(boardId, query, pageable);
        return ResponseEntity.ok(posts);
    }

    @Operation(summary = "전체 게시글 목록 조회 (통합 검색)", description = "모든 게시판을 대상으로 게시글을 조회합니다.")
    @GetMapping("/posts")
    public ResponseEntity<Page<PostListResponseDto>> getAllPosts(
            @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        Page<PostListResponseDto> posts = postService.searchPosts(null, query, pageable);
        return ResponseEntity.ok(posts);
    }

    // ... (상세 조회, 작성, 수정, 삭제, 스크랩 등 기존 코드 유지) ...
    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> getPostDetail(@PathVariable Long postId) {
        return ResponseEntity.ok(postService.getPostDetail(postId));
    }
    @PostMapping(value = "/boards/{boardId}/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostCreateResponseDto> createPost(@PathVariable Long boardId, @RequestPart("dto") @Validated PostCreateRequestDto dto, @RequestPart(value = "images", required = false) List<MultipartFile> images) throws IOException {
        return ResponseEntity.ok(postService.createPost(boardId, dto, images));
    }
    @PatchMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> updatePost(@PathVariable Long postId, @RequestBody @Validated PostUpdateRequestDto dto) {
        return ResponseEntity.ok(postService.updatePost(postId, dto));
    }
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePost(postId);
        return ResponseEntity.ok().build();
    }
    @PostMapping("/posts/{postId}/scrap")
    public ResponseEntity<ScrapResponseDto> togglePostScrap(@PathVariable Long postId) {
        return ResponseEntity.ok(postService.togglePostScrap(postId));
    }

    // 🔴 [수정] 인기글 조회 (정렬 파라미터 통일)
    @Operation(summary = "인기글 목록 조회", description = "좋아요 10개 이상인 게시글을 조회합니다.")
    @GetMapping("/posts/hot")
    public ResponseEntity<Page<PostListResponseDto>> getHotPosts(
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준 (LIKE 사용 가능)", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP", "POPULAR"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        // 'POPULAR'도 허용하고, 'LIKE'도 허용하여 내부적으로 같은 정렬 사용
        PostSortType sortType = parseSortType(sort);
        if (sortType == PostSortType.LIKE) {
            // 인기글의 '기본' 정렬이 필요하다면 여기서 조정 가능하지만, 
            // PostSortType.LIKE는 좋아요순이므로 의도와 부합함.
        }
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(postService.getHotPosts(pageable));
    }

    // [Helper] 문자열 -> Enum 변환 (오류 방지)
    private PostSortType parseSortType(String sort) {
        try {
            // LIKE -> LIKE, POPULAR -> LIKE (혹은 별도 정의) 매핑
            if ("POPULAR".equalsIgnoreCase(sort)) return PostSortType.LIKE; 
            return PostSortType.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            return PostSortType.LATEST; // 기본값
        }
    }
}