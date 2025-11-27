package com.campusya.dto.character;

import jakarta.validation.constraints.NotNull;

public record CharacterUpdateRequestDto(
        @NotNull(message = "캐릭터 ID는 필수입니다.")
        Long characterId
) {
}