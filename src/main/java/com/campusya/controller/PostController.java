package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

@Tag(name = "Post", description = "게시글(커뮤니티) API")
@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @Operation(summary = "게시판별 게시글 목록 조회",
               description = "특정 게시판(boardId)의 게시글 목록을 조회합니다. `query` 파라미터로 제목 검색이 가능합니다.\n\n" + // 👈 설명 수정
                             "[규칙]\n" +
                             "1. 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 글은 제외됩니다.\n" +
                             "2. **정렬: 항상 최신순(`createdAt DESC`)으로 고정**됩니다.")
    @ApiResponse(responseCode = "200", description = "게시글 목록 조회 성공")
    @Parameter(name = "page", description = "조회할 페이지 번호 (0부터 시작)", example = "0")
    @Parameter(name = "size", description = "한 페이지에 보여줄 개수", example = "10")
    @Parameter(name = "query", description = "검색할 게시글 제목 키워드 (선택 사항)", example = "교환학생") // 👈 [추가]
    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @PathVariable Long boardId,
            @RequestParam(required = false) String query, // 👈 [추가]
            @ParameterObject Pageable pageable) {
        
        Page<PostListResponseDto> posts = postService.getPostsByBoard(boardId, query, pageable); // 👈 query 전달
        return ResponseEntity.ok(posts);
    }

    @Operation(summary = "게시글 상세 조회", description = "특정 게시글(postId)의 상세 내용을 조회합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "게시글 상세 조회 성공"),
            @ApiResponse(responseCode = "400", description = "삭제되었거나 접근할 수 없는 게시글 (ILLEGAL_ARGUMENT)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDetailResponseDto> getPostDetail(@PathVariable Long postId) {
        PostDetailResponseDto response = postService.getPostDetail(postId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "게시글 작성 (이미지 포함)",
               description = "특정 게시판(boardId)에 새 게시글(텍스트 DTO)과 이미지(파일)를 함께 업로드합니다. (form-data key: 'dto', 'images')")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "게시글 작성 성공. 생성된 postId 반환"),
            @ApiResponse(responseCode = "400", description = "DTO 유효성 검사 실패 또는 게시판 정보 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "415", description = "Content-Type이 'multipart/form-data'가 아닌 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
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

    @Operation(summary = "게시글 수정", description = "본인이 작성한 게시글(postId)의 내용을 수정합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "게시글 수정 성공"),
            @ApiResponse(responseCode = "400", description = "게시글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "수정 권한이 없는 경우 (본인 글 아님)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping("/posts/{postId}")
    public ResponseEntity<Void> updatePost(
            @PathVariable Long postId,
            @RequestBody @Validated PostUpdateRequestDto dto) {
        postService.updatePost(postId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "게시글 삭제 (논리 삭제)", description = "본인이 작성한 게시글(postId)을 논리적으로 삭제(isHidden=true)합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "게시글 삭제 성공"),
            @ApiResponse(responseCode = "400", description = "게시글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "삭제 권한이 없는 경우 (본인 글 아님)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePost(postId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "인기글 목록 조회",
               description = "좋아요가 10개 이상인 게시글을 조회합니다.\n\n" +
                             "**[규칙]**\n" +
                             "1. 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 글은 제외됩니다.\n" +
                             "2. **정렬: 항상 최신순(`createdAt DESC`)으로 고정**됩니다. (현재 `sort` 파라미터는 지원하지 않습니다.)")
    @ApiResponse(responseCode = "200", description = "인기글 목록 조회 성공")
    @Parameter(name = "page", description = "조회할 페이지 번호 (0부터 시작)", example = "0")
    @Parameter(name = "size", description = "한 페이지에 보여줄 개수", example = "10")
    @GetMapping("/posts/hot")
    public ResponseEntity<Page<PostListResponseDto>> getHotPosts(@ParameterObject Pageable pageable) {
        Page<PostListResponseDto> posts = postService.getHotPosts(pageable);
        return ResponseEntity.ok(posts);
    }
}