package com.campusya.dto.post;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size; // 필요 시 유효성 검사

import java.util.Map;

public record PostUpdateRequestDto(
        @Schema(description = "게시글 제목 (수정 안 할 경우 null)", example = "수정된 제목")
        @Size(max = 100, message = "제목은 100자 이내여야 합니다.")
        String title,

        @Schema(description = "게시글 내용 (수정 안 할 경우 null)", example = "수정된 내용입니다.")
        String content,

        @Schema(description = "익명 여부 (수정 안 할 경우 null)")
        Boolean isAnonymous,

        @Schema(description = "동적 폼 데이터 (수정 안 할 경우 null)", example = "{\"mbti\": \"INFJ\", \"region\": \"서울\"}")
        Map<String, Object> metadata
) {
}