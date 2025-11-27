// src/main/java/com/campusya/dto/character/CharacterResponseDto.java
package com.campusya.dto.character;

import com.campusya.domain.character.CampusCharacter; // 👈 [필수] 이 import가 추가되어야 합니다.
import com.campusya.domain.character.Character;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record CharacterResponseDto(
        @Schema(description = "캐릭터 ID") Long characterId,
        @Schema(description = "캐릭터 이름") String name,
        @Schema(description = "선택 화면용 이미지 URL") String selectionImageUrl,
        @Schema(description = "선택 화면용 움짤(GIF) URL") String selectionGifUrl,
        @Schema(description = "선택 시 대사") String selectionMessage,
        @Schema(description = "기본 캐릭터 여부") boolean isDefault
) {
    // CampusCharacter를 인자로 받는 from 메서드
    public static CharacterResponseDto from(CampusCharacter cc) {
        return CharacterResponseDto.builder()
                .characterId(cc.getCharacter().getId())
                .name(cc.getCharacter().getName())
                .selectionImageUrl(cc.getCharacter().getSelectionImageUrl())
                .selectionGifUrl(cc.getCharacter().getSelectionGifUrl())
                .selectionMessage(cc.getCharacter().getSelectionMessage())
                .isDefault(cc.getIsDefault()) // 매핑 테이블의 isDefault 사용
                .build();
    }
}