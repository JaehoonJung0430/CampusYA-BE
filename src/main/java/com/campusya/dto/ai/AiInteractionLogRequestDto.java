package com.campusya.dto.ai;

import com.campusya.domain.enums.AiInteractionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record AiInteractionLogRequestDto(
        @NotNull(message = "액션 타입은 필수입니다.")
        @Schema(description = "인터랙션 종류 (미리 정의된 Enum 값만 허용)", example = "SOURCE_CLICK")
        AiInteractionType actionType, // 👇 [수정됨] String -> AiInteractionType Enum으로 변경
        
        @Schema(description = "상세 메타데이터. \n* SOURCE_CLICK 및 SOURCE_EXPAND의 경우 어떤 출처를 눌렀는지 파악하기 위해 `sourceType` (NOTICE, POST, PETITION 중 1)과 `sourceId` (글 번호)를 반드시 포함해주세요.", 
                example = "{\"sourceType\": \"NOTICE\", \"sourceId\": 123, \"clickPosition\": 1}")
        Map<String, Object> actionMetadata
) {
}