package com.campusya.dto.ai;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRoomTitleUpdateRequestDto(
    @Schema(description = "변경할 채팅방 제목", example = "운영체제 중간고사 준비방")
    @NotBlank(message = "제목은 비어있을 수 없습니다.")
    @Size(max = 50, message = "제목은 50자 이내여야 합니다.")
    String title
) {}