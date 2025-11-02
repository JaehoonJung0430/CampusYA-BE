package com.campusya.dto.post;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record PostCreateRequestDto(
        @Schema(description = "게시글 제목", example = "새로운 글 제목입니다.")
        @NotBlank(message = "제목은 필수 입력값입니다.")
        String title,

        @Schema(description = "게시글 내용", example = "게시글 내용입니다.")
        @NotBlank(message = "내용은 필수 입력값입니다.")
        String content,

        @Schema(description = "익명 여부 (true/false)", example = "false")
        @NotNull(message = "익명 여부는 필수 입력값입니다.")
        Boolean isAnonymous
) {
}