package com.campusya.dto.like;

import lombok.Builder;

@Builder
public record LikeResponseDto(
        int likeCount
) {
}