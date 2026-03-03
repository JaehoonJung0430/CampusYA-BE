package com.campusya.repository.ai;

import com.campusya.domain.ai.AiGenerationLog;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface AiGenerationLogRepository extends JpaRepository<AiGenerationLog, Long> {
    
    // [기존 AiUsageLogRepository 기능 이관] 오늘 사용한 총 토큰 계산
    // - join을 통해 user를 필터링합니다. (AiGenerationLog -> AiChatMessage -> AiChatRoom -> User)
    @Query("""
        SELECT SUM(g.totalTokens) FROM AiGenerationLog g 
        JOIN g.message m JOIN m.chatRoom r 
        WHERE r.user = :user AND g.createdAt >= :startOfDay
    """)
    Integer findTotalTokensUsedTodayByUser(@Param("user") User user, @Param("startOfDay") LocalDateTime startOfDay);
}