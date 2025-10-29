package com.campusya.repository.ai;

import com.campusya.domain.ai.AiHistory;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AiHistoryRepository extends JpaRepository<AiHistory, Long> {
    Page<AiHistory> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);
}