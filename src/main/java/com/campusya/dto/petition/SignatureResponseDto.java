package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

// 👇 [신규] 서명 목록 반환용 DTO
@Builder
public record SignatureResponseDto(
        @Schema(description = "서명 고유 ID", example = "101")
        Long signatureId,

        @Schema(description = "서명 메시지", example = "동의합니다. 학생들의 학습권 보장이 시급합니다.")
        String message,

        @Schema(description = "서명 작성 시간", example = "2024-05-20T14:30:00")
        LocalDateTime createdAt
) {
}