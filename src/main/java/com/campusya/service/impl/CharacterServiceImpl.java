package com.campusya.service.impl;

import com.campusya.domain.character.CampusCharacter;
import com.campusya.dto.character.CharacterResponseDto;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.service.CharacterService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CharacterServiceImpl implements CharacterService {

    private final CampusCharacterRepository campusCharacterRepository;

    @Override
    public List<CharacterResponseDto> getCharactersByCampus(Long campusId) {
        return campusCharacterRepository.findAllByCampusId(campusId)
                .stream()
                // .map(CampusCharacter::getCharacter)  <-- 이거 삭제! (CampusCharacter 객체 자체가 필요함)
                .map(CharacterResponseDto::from)        // 👈 CampusCharacter를 그대로 넘김
                .collect(Collectors.toList());
    }
}