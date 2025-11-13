// src/main/java/com/campusya/repository/character/CharacterImageRepository.java
package com.campusya.repository.character;

import com.campusya.domain.character.CharacterImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.campusya.domain.character.Character;
import com.campusya.domain.enums.CharacterImageType;

import java.util.List; // 👈 [신규]
import java.util.Optional;

@Repository
public interface CharacterImageRepository extends JpaRepository<CharacterImage, Long> {
    
    // (기존) 특정 캐릭터와 타입에 맞는 이미지 중 가장 먼저 생성된 이미지 하나만 찾음
    Optional<CharacterImage> findFirstByCharacterAndTypeOrderByIdAsc(Character character, CharacterImageType type);

    /**
     * [신규] 특정 캐릭터와 타입에 맞는 '모든' 이미지 리스트를 조회합니다.
     */
    List<CharacterImage> findAllByCharacterAndType(Character character, CharacterImageType type);
}