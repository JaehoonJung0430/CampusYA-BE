package com.campusya.dto.character;

import com.campusya.domain.character.CampusCharacter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record CharacterResponseDto(
        @Schema(description = "캐릭터 ID") Long characterId,
        @Schema(description = "캐릭터 이름") String name,
        
        // 👇 [추가] 캐릭터 성격 (Personality) 필드
        @Schema(description = "캐릭터 성격 (페르소나)") String personality,

        @Schema(description = "선택 화면용 이미지 URL") String selectionImageUrl,
        @Schema(description = "선택 화면용 움짤(GIF) URL") String selectionGifUrl,
        @Schema(description = "선택 시 대사") String selectionMessage,
        @Schema(description = "기본 캐릭터 여부") boolean isDefault
) {
    public static CharacterResponseDto from(CampusCharacter cc) {
        return CharacterResponseDto.builder()
                .characterId(cc.getCharacter().getId())
                .name(cc.getCharacter().getName())
                .personality(cc.getCharacter().getPersonality()) // 👈 [추가] 매핑 로직
                .selectionImageUrl(cc.getCharacter().getSelectionImageUrl())
                .selectionGifUrl(cc.getCharacter().getSelectionGifUrl())
                .selectionMessage(cc.getCharacter().getSelectionMessage())
                .isDefault(cc.getIsDefault())
                .build();
    }
}