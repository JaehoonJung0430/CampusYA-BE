package com.campusya.repository.character;

import com.campusya.domain.character.AiGreeting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiGreetingRepository extends JpaRepository<AiGreeting, Long> {
    List<AiGreeting> findAllByIsActiveTrue();
}