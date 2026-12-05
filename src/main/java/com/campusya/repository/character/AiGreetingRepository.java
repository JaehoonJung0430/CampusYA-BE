// src/main/java/com/campusya/repository/character/AiGreetingRepository.java
package com.campusya.repository.character;

import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.Character;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiGreetingRepository extends JpaRepository<AiGreeting, Long> {

    // 관리자용
    List<AiGreeting> findAllByIsActiveTrue();

    /**
     * 특정 캐릭터에 속한 활성화된 모든 인사말을 조회합니다.
     */
    List<AiGreeting> findAllByCharacterAndIsActiveTrue(Character character);
}