package com.campusya.dto.term;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record TermConsentResponseDto(
        @Schema(description = "약관 ID", example = "5")
        Long termId,
        
        @Schema(description = "약관 제목", example = "혜택 및 이벤트 알림 수신 동의 (광고성 정보 포함)")
        String title,
        
        @Schema(description = "필수 약관 여부 (true면 프론트엔드에서 토글 불가 처리)", example = "false")
        Boolean isRequired,
        
        @Schema(description = "현재 동의 상태 (true: On/동의됨, false: Off/미동의 혹은 철회됨)", example = "true")
        Boolean isAgreed
) {
}