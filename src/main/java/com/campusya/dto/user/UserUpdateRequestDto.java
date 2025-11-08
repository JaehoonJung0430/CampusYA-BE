// src/main/java/com/campusya/dto/user/UserUpdateRequestDto.java
package com.campusya.dto.user;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import com.campusya.dto.auth.DepartmentInfo;
import lombok.Builder;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

@Builder
public record UserUpdateRequestDto(
        @Schema(description = "변경할 새 닉네임 (변경 안 할 시 null)", example = "새로운캠비")
        String nickname,

        @Schema(description = "변경할 사용자 구분 (변경 안 할 시 null)", example = "GRAD")
        UserType userType,

        @Schema(description = "변경할 입학년도 (변경 안 할 시 null)", example = "2024") // 👈 [추가]
        Integer entranceYear, 

        @Schema(description = "변경할 학년 (변경 안 할 시 null)", example = "3")
        Integer grade,

        @Schema(description = "변경할 재학 상태 (변경 안 할 시 null)", example = "LEAVE_OF_ABSENCE")
        EnrollmentStatus enrollmentStatus,

        @Schema(description = "새롭게 설정할 전체 학과 목록 (변경 안 할 시 null)")
        List<DepartmentInfo> departments
) {
}