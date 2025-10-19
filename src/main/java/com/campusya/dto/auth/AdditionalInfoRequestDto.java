package com.campusya.dto.auth;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.List;

@Builder
public record AdditionalInfoRequestDto(
        @NotNull(message = "사용자 구분은 필수입니다.")
        UserType userType,

        @NotNull(message = "입학년도는 필수입니다.")
        Integer entranceYear,

        @NotNull(message = "학년은 필수입니다.")
        Integer grade,
        
        @NotNull(message = "재학 상태는 필수입니다.")
        EnrollmentStatus enrollmentStatus,

        @NotEmpty(message = "학과는 최소 1개 이상 선택해야 합니다.")
        List<DepartmentInfo> departments
) {
}