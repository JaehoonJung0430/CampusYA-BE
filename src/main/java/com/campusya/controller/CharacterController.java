package com.campusya.controller;

import com.campusya.dto.character.CharacterResponseDto;
import com.campusya.service.CharacterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Character", description = "AI 캐릭터 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/characters")
public class CharacterController {

    private final CharacterService characterService;

    @Operation(summary = "캠퍼스별 캐릭터 목록 조회", description = "특정 캠퍼스에서 선택 가능한 모든 캐릭터 목록을 반환합니다.")
    @GetMapping("/campus/{campusId}")
    public ResponseEntity<List<CharacterResponseDto>> getCharactersByCampus(@PathVariable Long campusId) {
        return ResponseEntity.ok(characterService.getCharactersByCampus(campusId));
    }
}