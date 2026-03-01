package com.campusya.dto.term;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record TermResponseDto(
        @Schema(description = "약관 ID", example = "1")
        Long termId,
        
        @Schema(description = "약관 제목", example = "서비스 이용약관 동의")
        String title,
        
        @Schema(description = "약관 내용 (스냅샷 텍스트, 프론트에서 무시 가능)", example = "본 약관은...")
        String content,

        @Schema(description = "외부 약관 링크 (노션 등)", example = "https://campusya.notion.site/terms-v1-0")
        String linkUrl,
        
        @Schema(description = "필수 동의 여부", example = "true")
        Boolean isRequired,
        
        @Schema(description = "약관 버전", example = "v1.0")
        String version
) {
}