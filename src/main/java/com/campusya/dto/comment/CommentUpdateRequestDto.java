package com.campusya.dto.comment;

import lombok.Builder;

@Builder
public record CommentUpdateRequestDto(
        String content,
        Boolean isAnonymous
) {
}