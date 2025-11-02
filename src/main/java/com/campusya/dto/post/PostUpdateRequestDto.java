package com.campusya.dto.post;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record PostUpdateRequestDto(
        @Schema(description = "수정할 제목 (변경 안 할 시 null)", example = "수정된 제목")
        String title,
        
        @Schema(description = "수정할 내용 (변경 안 할 시 null)", example = "수정된 내용")
        String content,
        
        @Schema(description = "수정할 익명 여부 (변경 안 할 시 null)", example = "true")
        Boolean isAnonymous
) {
}