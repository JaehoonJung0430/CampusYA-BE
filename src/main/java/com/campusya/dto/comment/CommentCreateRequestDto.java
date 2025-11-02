package com.campusya.dto.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record CommentCreateRequestDto(
        @Schema(description = "댓글 내용", example = "좋은 글이네요!")
        @NotBlank(message = "댓글 내용은 필수 입력값입니다.")
        String content,

        @Schema(description = "익명 여부 (true/false)", example = "true")
        @NotNull(message = "익명 여부는 필수 입력값입니다.")
        Boolean isAnonymous,

        @Schema(description = "대댓글일 경우 부모 댓글의 ID (일반 댓글일 경우 null 또는 미포함)", example = "12")
        Long parentCommentId
) {
}