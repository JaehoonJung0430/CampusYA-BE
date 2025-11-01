package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.comment.CommentCreateRequestDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.comment.CommentUpdateRequestDto;
import com.campusya.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Comment", description = "댓글/대댓글 API")
@RestController
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @Operation(summary = "댓글/대댓글 작성", description = "특정 게시글(postId)에 댓글을 작성합니다. 대댓글을 작성하려면 `parentCommentId`에 부모 댓글의 ID를 포함시키세요.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "댓글 작성 성공. 생성된 댓글 정보(계층 구조 포함) 반환"),
            @ApiResponse(responseCode = "400", description = "게시글 또는 부모 댓글 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentResponseDto> createComment(
            @PathVariable Long postId,
            @RequestBody @Validated CommentCreateRequestDto dto) {
        CommentResponseDto response = commentService.createComment(postId, dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "댓글/대댓글 수정", description = "본인이 작성한 댓글(commentId)의 내용을 수정합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "댓글 수정 성공"),
            @ApiResponse(responseCode = "400", description = "댓글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "수정 권한이 없는 경우 (본인 댓글 아님)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<Void> updateComment(
            @PathVariable Long commentId,
            @RequestBody @Validated CommentUpdateRequestDto dto) {
        commentService.updateComment(commentId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "댓글/대댓글 삭제 (논리 삭제)", description = "본인이 작성한 댓글(commentId)을 논리적으로 삭제합니다. (대댓글은 유지됨)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "댓글 삭제 성공"),
            @ApiResponse(responseCode = "400", description = "댓글을 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "삭제 권한이 없는 경우 (본인 댓글 아님)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long commentId) {
        commentService.deleteComment(commentId);
        return ResponseEntity.ok().build();
    }
}