package com.campusya.repository.character;

import com.campusya.domain.character.CharacterImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.campusya.domain.character.Character;
import com.campusya.domain.enums.CharacterImageType;
import java.util.Optional;

@Repository
public interface CharacterImageRepository extends JpaRepository<CharacterImage, Long> {
    // 특정 캐릭터와 타입에 맞는 이미지 중 가장 먼저 생성된(ID가 가장 낮은) 이미지 하나만 찾음
    Optional<CharacterImage> findFirstByCharacterAndTypeOrderByIdAsc(Character character, CharacterImageType type);
}