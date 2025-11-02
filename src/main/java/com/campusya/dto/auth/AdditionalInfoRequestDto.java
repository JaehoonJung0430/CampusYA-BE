package com.campusya.dto.auth;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.List;

@Builder
public record AdditionalInfoRequestDto(
        @Schema(description = "사용자 구분 (학부생, 대학원생 등)", example = "UNDERGRAD")
        @NotNull(message = "사용자 구분은 필수입니다.")
        UserType userType,

        @Schema(description = "입학년도", example = "2023")
        @NotNull(message = "입학년도는 필수입니다.")
        Integer entranceYear,
        
        @Schema(description = "현재 학년", example = "2")
        @NotNull(message = "학년은 필수입니다.")
        Integer grade,

        @Schema(description = "재학 상태 (재학, 휴학 등)", example = "ENROLLED")
        @NotNull(message = "재학 상태는 필수입니다.")
        EnrollmentStatus enrollmentStatus,

        @Schema(description = "학과 목록 (최소 1개 이상)")
        @NotEmpty(message = "학과는 최소 1개 이상 선택해야 합니다.")
        List<DepartmentInfo> departments
) {
}