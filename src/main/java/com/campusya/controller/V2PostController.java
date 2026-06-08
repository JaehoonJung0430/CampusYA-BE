package com.campusya.controller.v2;

import com.campusya.domain.enums.PostSortType;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "V2 Post", description = "V2 게시글 API (외부인 목록 조회용)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/v2/campuses/{campusId}")
public class V2PostController {

    private final PostService postService;

    @Operation(summary = "게시판별 게시글 목록 조회",
               description = "특정 캠퍼스의 단일 게시판 게시글 목록을 조회합니다. 정렬 기능을 제공합니다.\n" +
                             "🚨 **주의:** 외부인은 목록만 볼 수 있으며, 내 좋아요/스크랩 여부(isLiked, isScrapped)는 false로 반환됩니다.")
    @GetMapping("/boards/{boardId}/posts")
    public ResponseEntity<Page<PostListResponseDto>> getPostsByBoard(
            @Parameter(description = "조회할 캠퍼스 ID", example = "1") @PathVariable Long campusId,
            @Parameter(description = "게시판 ID", example = "10") @PathVariable Long boardId,
            @Parameter(description = "검색어 (제목+내용)") @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준 (기본값: LATEST)",
                       schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST"))
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(postService.searchPostsV2(campusId, boardId, query, pageable));
    }

    @Operation(summary = "전체 게시글 목록 조회 (통합 검색)",
               description = "특정 캠퍼스의 모든 게시판을 대상으로 게시글을 조회합니다.")
    @GetMapping("/posts")
    public ResponseEntity<Page<PostListResponseDto>> getAllPosts(
            @Parameter(description = "조회할 캠퍼스 ID", example = "1") @PathVariable Long campusId,
            @Parameter(description = "검색어 (제목+내용)") @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준 (기본값: LATEST)",
                       schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST"))
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(postService.searchPostsV2(campusId, null, query, pageable));
    }

    @Operation(summary = "인기글 목록 조회", description = "특정 캠퍼스의 좋아요 10개 이상인 게시글(HOT)을 조회합니다.")
    @GetMapping("/posts/hot")
    public ResponseEntity<Page<PostListResponseDto>> getHotPosts(
            @Parameter(description = "조회할 캠퍼스 ID", example = "1") @PathVariable Long campusId,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준 (LIKE 사용 가능)", 
                       schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP", "POPULAR"}, defaultValue = "LATEST"))
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = parseSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(postService.getHotPostsV2(campusId, pageable));
    }

    /*
     * 🚨 [기획/보안 정책] 외부인(비로그인) 게시글 상세 조회 및 상호작용 기능 차단
     * 게시글 본문, 댓글, 스크랩, 글쓰기, 수정, 삭제 등의 기능은 로그인한 유저(V1 API)만 접근 가능합니다.
     * @Operation(summary = "게시글 상세 조회 (정책상 비활성화)", description = "특정 게시글의 상세 내용을 조회합니다.")
     * @GetMapping("/posts/{postId}")
     * ...
     */

    private PostSortType parseSortType(String sort) {
        try {
            if ("POPULAR".equalsIgnoreCase(sort)) return PostSortType.LIKE;
            return PostSortType.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            return PostSortType.LATEST;
        }
    }
}