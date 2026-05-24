package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "관리자용: 과거 청원 추출(Export) 재발급 응답 DTO")
public record ExportReissueResponseDto(
        @Schema(description = "새로 발급된 24시간 유효 다운로드 링크")
        String downloadUrl,
        
        @Schema(description = "복호화된 ZIP 파일 평문 비밀번호")
        String plainPassword,
        
        @Schema(description = "최초 추출 요청 일시")
        LocalDateTime exportedAt,
        
        @Schema(description = "최초 추출 요청자 이메일")
        String requesterEmail
) {}