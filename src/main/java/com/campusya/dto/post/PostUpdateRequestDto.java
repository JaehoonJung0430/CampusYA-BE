package com.campusya.dto.post;

import lombok.Builder;

@Builder
public record PostUpdateRequestDto(
        String title,
        String content,
        Boolean isAnonymous
) {
}