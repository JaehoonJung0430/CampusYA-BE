package com.campusya.repository.ai;

import com.campusya.domain.ai.AiTopQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiTopQuestionRepository extends JpaRepository<AiTopQuestion, Long> {
    List<AiTopQuestion> findTop3ByCampusIdAndIsActiveTrueOrderByDisplayOrderAsc(Long campusId);
}