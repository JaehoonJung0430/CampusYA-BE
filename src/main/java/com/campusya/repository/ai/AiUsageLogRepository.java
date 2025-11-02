package com.campusya.repository.ai;

import com.campusya.domain.ai.AiUsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;

@Repository
public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, Long> {
    @Query("SELECT SUM(a.totalTokens) FROM AiUsageLog a WHERE a.user = :user AND a.usageDate = :today")
    Integer findTotalTokensUsedTodayByUser(@Param("user") User user, @Param("today") LocalDate today);
}