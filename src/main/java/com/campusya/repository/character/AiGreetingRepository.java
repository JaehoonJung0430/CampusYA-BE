package com.campusya.repository.character;

import com.campusya.domain.character.AiGreeting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AiGreetingRepository extends JpaRepository<AiGreeting, Long> {
}