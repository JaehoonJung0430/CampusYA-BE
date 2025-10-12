package com.campusya.dto.auth;

import com.campusya.domain.enums.MajorType;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record DepartmentInfo(
        @NotNull
        Long departmentId,

        @NotNull
        MajorType majorType
) {
}