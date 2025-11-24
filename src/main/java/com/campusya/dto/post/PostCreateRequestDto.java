package com.campusya.dto.post;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;

public record PostCreateRequestDto(
        @NotBlank(message = "제목은 필수입니다.")
        @Schema(description = "게시글 제목")
        String title,

        @NotBlank(message = "내용은 필수입니다.")
        @Schema(description = "게시글 내용")
        String content,

        @Schema(description = "익명 여부 (true/false)")
        boolean isAnonymous,

        @Schema(description = "추가 메타데이터 (맛집 평점, 위치 등)", example = "{\"rating\": 5, \"location\": \"정문\"}")
        Map<String, Object> metadata // 👈 [추가] JSON 그대로 받음
) {
}