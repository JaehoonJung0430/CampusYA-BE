// src/main/java/com/campusya/dto/auth/AdditionalInfoRequestDto.java
package com.campusya.dto.auth;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.List;

@Builder
public record AdditionalInfoRequestDto(
        @Schema(description = "사용자 구분 (학부생, 대학원생 등)", example = "UNDERGRAD")
        @NotNull(message = "사용자 구분은 필수입니다.")
        UserType userType,

        @Schema(description = "입학년도 (학생 타입이 아닐 경우 null)", example = "2023")
        // 👈 [수정] @NotNull 제거
        Integer entranceYear,
        
        @Schema(description = "현재 학년 (학생 타입이 아니거나 졸업생일 경우 null)", example = "2")
        // 👈 [수정] @NotNull 제거
        Integer grade,

        @Schema(description = "재학 상태 (학생 타입이 아닐 경우 null)", example = "ENROLLED")
        // 👈 [수정] @NotNull 제거
        EnrollmentStatus enrollmentStatus,

        @Schema(description = "학과 목록 (최소 1개 이상)")
        @NotEmpty(message = "학과는 최소 1개 이상 선택해야 합니다.")
        List<DepartmentInfo> departments,

        @Schema(description = "동의한 약관 ID 목록", example = "[1, 2, 3, 4, 5]")
        @NotEmpty(message = "최소한 필수 약관에는 동의해야 합니다.")
        List<Long> agreedTermIds
) {
}