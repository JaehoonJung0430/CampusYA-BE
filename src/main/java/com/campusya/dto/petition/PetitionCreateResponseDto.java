package com.campusya.dto.petition;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record PetitionCreateResponseDto(
        @Schema(description = "생성된 청원 고유 ID", example = "15")
        Long petitionId
) {
}