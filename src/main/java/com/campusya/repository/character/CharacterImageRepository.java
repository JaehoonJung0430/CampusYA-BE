package com.campusya.repository.character;

import com.campusya.domain.character.CharacterImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.campusya.domain.character.Character;
import com.campusya.domain.enums.CharacterImageType;
import java.util.Optional;

@Repository
public interface CharacterImageRepository extends JpaRepository<CharacterImage, Long> {
    Optional<CharacterImage> findByCharacterAndType(Character character, CharacterImageType type);
}