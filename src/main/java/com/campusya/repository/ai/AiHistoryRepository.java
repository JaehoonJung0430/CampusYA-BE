package com.campusya.repository.ai;

import com.campusya.domain.ai.AiHistory;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiHistoryRepository extends JpaRepository<AiHistory, Long> {
    Page<AiHistory> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    List<AiHistory> findTop3ByUserOrderByIdDesc(User user);
}