package com.campusya.dto.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record CommentUpdateRequestDto(
        @Schema(description = "수정할 댓글 내용 (변경 안 할 시 null)", example = "정말 좋은 글이네요!")
        String content,
        
        @Schema(description = "수정할 익명 여부 (변경 안 할 시 null)", example = "false")
        Boolean isAnonymous
) {
}