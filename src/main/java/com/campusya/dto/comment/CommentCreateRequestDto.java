package com.campusya.dto.comment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record CommentCreateRequestDto(
        @NotBlank(message = "댓글 내용은 필수 입력값입니다.")
        String content,

        @NotNull(message = "익명 여부는 필수 입력값입니다.")
        Boolean isAnonymous,

        Long parentCommentId
) {
}