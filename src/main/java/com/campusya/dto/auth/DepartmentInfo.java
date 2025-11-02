package com.campusya.dto.auth;

import com.campusya.domain.enums.MajorType;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record DepartmentInfo(
        @Schema(description = "학과 고유 ID", example = "101")
        @NotNull
        Long departmentId,

        @Schema(description = "전공 구분 (주전공, 복수전공 등)", example = "PRIMARY")
        @NotNull
        MajorType majorType
) {
}