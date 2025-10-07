package com.campusya.repository.character;

import com.campusya.domain.character.CharacterImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CharacterImageRepository extends JpaRepository<CharacterImage, Long> {
}