package com.campusya.service;

import com.campusya.dto.character.CharacterResponseDto;
import java.util.List;

public interface CharacterService {
    List<CharacterResponseDto> getCharactersByCampus(Long campusId);
}