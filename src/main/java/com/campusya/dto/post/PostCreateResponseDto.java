package com.campusya.dto.post;

import lombok.Builder;

@Builder
public record PostCreateResponseDto(
        Long postId
) {
}