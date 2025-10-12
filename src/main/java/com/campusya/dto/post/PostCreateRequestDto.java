package com.campusya.dto.post;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record PostCreateRequestDto(
        @NotBlank(message = "제목은 필수 입력값입니다.")
        String title,
        
        @NotBlank(message = "내용은 필수 입력값입니다.")
        String content,

        @NotNull(message = "익명 여부는 필수 입력값입니다.")
        Boolean isAnonymous
) {
}