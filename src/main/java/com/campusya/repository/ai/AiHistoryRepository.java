package com.campusya.repository.ai;

import com.campusya.domain.ai.AiHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AiHistoryRepository extends JpaRepository<AiHistory, Long> {
}