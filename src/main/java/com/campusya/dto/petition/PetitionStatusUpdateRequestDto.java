package com.campusya.dto.petition;

import com.campusya.domain.enums.PetitionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "관리자가 선택 가능한 청원 상태 변경 요청 DTO")
public record PetitionStatusUpdateRequestDto(
        @NotNull(message = "청원 상태는 필수입니다.")
        @Schema(description = "변경할 청원 상태", type = "string", allowableValues = {"ONGOING", "EXPIRED", "WAITING", "ANSWERED"}, example = "ANSWERED")
        PetitionStatus status
) {
}
