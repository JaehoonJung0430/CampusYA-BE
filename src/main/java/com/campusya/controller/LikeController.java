package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.like.LikeResponseDto;
import com.campusya.service.LikeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Like", description = "좋아요 토글(Toggle) API")
@RestController
@RequiredArgsConstructor
public class LikeController {

    private final LikeService likeService;

    @Operation(summary = "게시글 좋아요 토글", description = "특정 게시글(postId)에 좋아요를 누르거나 취소합니다. (본인 글 가능)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "좋아요 토글 성공. 갱신된 총 좋아요 수 반환"),
            @ApiResponse(responseCode = "400", description = "게시글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/posts/{postId}/like")
    public ResponseEntity<LikeResponseDto> togglePostLike(@PathVariable Long postId) {
        LikeResponseDto response = likeService.togglePostLike(postId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "댓글 좋아요 토글", description = "특정 댓글(commentId)에 좋아요를 누르거나 취소합니다. (본인 댓글 가능)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "좋아요 토글 성공. 갱신된 총 좋아요 수 반환"),
            @ApiResponse(responseCode = "400", description = "댓글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/comments/{commentId}/like")
    public ResponseEntity<LikeResponseDto> toggleCommentLike(@PathVariable Long commentId) {
        LikeResponseDto response = likeService.toggleCommentLike(commentId);
        return ResponseEntity.ok(response);
    }
}