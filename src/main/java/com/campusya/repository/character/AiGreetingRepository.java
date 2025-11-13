// src/main/java/com/campusya/repository/character/AiGreetingRepository.java
package com.campusya.repository.character;

import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.Character; // 👈 [추가]
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiGreetingRepository extends JpaRepository<AiGreeting, Long> {

    // 👈 [수정] 이 메서드는 삭제하거나, 관리자용으로만 사용합니다.
    List<AiGreeting> findAllByIsActiveTrue();

    /**
     * [신규] 특정 캐릭터에 속한 활성화된 모든 인사말을 조회합니다.
     */
    List<AiGreeting> findAllByCharacterAndIsActiveTrue(Character character);
}