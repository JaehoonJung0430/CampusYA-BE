package com.campusya.dto.petition;

import com.campusya.domain.enums.PetitionCategory; // 👈 Enum 임포트
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record PetitionCreateRequestDto(
        @NotBlank(message = "제목은 필수입니다.")
        @Schema(description = "청원 제목", example = "도서관 의자 교체 건의")
        String title,

        @NotBlank(message = "내용은 필수입니다.")
        @Schema(description = "청원 내용 (마크다운 지원)", example = "현재 의자가 너무 낡아서 허리가 아픕니다...")
        String content,

        @NotNull(message = "카테고리는 필수입니다.")
        @Schema(description = "청원 카테고리 (FACILITY, ACADEMIC, WELFARE, FINANCE, HUMAN_RIGHTS, ETC)", example = "FACILITY")
        PetitionCategory category,

        @Schema(description = "동의한 약관 ID 목록", example = "[1, 2]")
        List<Long> agreedTermIds
) {
}