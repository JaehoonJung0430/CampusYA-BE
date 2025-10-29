package com.campusya.repository.character;

import com.campusya.domain.character.Character;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface CharacterRepository extends JpaRepository<Character, Long> {
    // 캠퍼스 ID로 가장 먼저 생성된(ID가 가장 낮은) 캐릭터 하나만 찾음
    Optional<Character> findFirstByCampusIdOrderByIdAsc(Long campusId);
}