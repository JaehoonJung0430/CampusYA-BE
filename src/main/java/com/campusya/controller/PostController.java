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

    // 1. 게시판별 조회
    @Operation(summary = "게시판별 게시글 목록 조회",
               description = "특정 게시판의 게시글 목록을 조회합니다. 정렬 기능을 제공합니다.")
    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @PathVariable Long boardId,
            @RequestParam(required = false) String query,
            
            // 👇 [수정] Enum 정렬 적용
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "페이지 크기", example = "10")
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준 (기본값: LATEST)",
                       schema = @Schema(
                           type = "string", 
                           allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"},
                           defaultValue = "LATEST"
                       ))
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        Page<PostListResponseDto> posts = postService.searchPosts(boardId, query, pageable);
        return ResponseEntity.ok(posts);
    }

    // 2. 전체 검색 (통합 검색)
    @Operation(summary = "전체 게시글 목록 조회 (통합 검색)",
               description = "모든 게시판을 대상으로 게시글을 조회합니다.")
    @GetMapping("/posts")
    public ResponseEntity<Page<PostListResponseDto>> getAllPosts(
            @RequestParam(required = false) String query,

            // 👇 [수정] Enum 정렬 적용
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "페이지 크기", example = "10")
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준 (기본값: LATEST)",
                       schema = @Schema(
                           type = "string", 
                           allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"},
                           defaultValue = "LATEST"
                       ))
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        Page<PostListResponseDto> posts = postService.searchPosts(null, query, pageable);
        return ResponseEntity.ok(posts);
    }

    @Operation(summary = "게시글 상세 조회", description = "특정 게시글의 상세 내용을 조회합니다. 조회수가 1 증가합니다.")
    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> getPostDetail(@PathVariable Long postId) {
        PostDetailResponseDto response = postService.getPostDetail(postId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "게시글 작성 (이미지 포함)", description = "새 게시글을 작성합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "작성 성공", content = @Content(schema = @Schema(implementation = PostCreateResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "잘못된 요청", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "413", description = "파일 용량 초과 (10MB 제한)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping(value = "/boards/{boardId}/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostCreateResponseDto> createPost(
            @PathVariable Long boardId,
            @RequestPart("dto") @Validated PostCreateRequestDto dto,
            @RequestPart(value = "images", required = false) List<MultipartFile> images
    ) throws IOException {
        PostCreateResponseDto response = postService.createPost(boardId, dto, images);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "게시글 수정", 
            description = """
                본인이 작성한 게시글을 수정합니다.
                
                **[주의]** 경로가 `/posts/{postId}`입니다.
                제목(title), 내용(content), 익명여부(isAnonymous), 메타데이터(metadata) 중 변경할 필드만 보내면 됩니다.
                """
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "수정 성공", content = @Content(schema = @Schema(implementation = PostDetailResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "잘못된 요청 데이터", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "수정 권한 없음 (본인 글 아님)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 게시글", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping("/posts/{postId}") // 👈 [수정됨] 경로를 /posts/{postId}로 명확히 지정하여 405 에러 해결
    public ResponseEntity<PostDetailResponseDto> updatePost(
            @Parameter(description = "수정할 게시글의 ID") @PathVariable Long postId,
            @RequestBody @Validated PostUpdateRequestDto dto
    ) {
        return ResponseEntity.ok(postService.updatePost(postId, dto));
    }

    @Operation(summary = "게시글 삭제", description = "본인이 작성한 게시글을 삭제합니다.")
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePost(postId);
        return ResponseEntity.ok().build();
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
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(postService.getHotPosts(pageable));
    }

    // 👇 [신규] 게시글 스크랩 토글
    @Operation(summary = "게시글 스크랩 토글", description = "특정 게시글을 스크랩(보관)하거나 취소합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "토글 성공", content = @Content(schema = @Schema(implementation = ScrapResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "존재하지 않는 게시글", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/posts/{postId}/scrap")
    public ResponseEntity<ScrapResponseDto> togglePostScrap(@PathVariable Long postId) {
        ScrapResponseDto response = postService.togglePostScrap(postId);
        return ResponseEntity.ok(response);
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