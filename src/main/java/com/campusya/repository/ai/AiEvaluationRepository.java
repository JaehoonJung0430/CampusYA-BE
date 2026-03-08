package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiEvaluation;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AiEvaluationRepository extends JpaRepository<AiEvaluation, Long> {
    
    // UPSERT 및 단건 조회용
    Optional<AiEvaluation> findByMessageAndUser(AiChatMessage message, User user);

    // [버그 픽스] 기존 JPA 네이밍 룰 오작동으로 인한 null 반환 이슈 해결
    // 명시적인 JPQL을 사용하여 N+1 없이 확실하게 맵핑된 평가 내역을 가져옵니다.
    @Query("SELECT e FROM AiEvaluation e WHERE e.message.id IN :messageIds AND e.user.id = :userId")
    List<AiEvaluation> findByMessageIdInAndUserId(@Param("messageIds") List<Long> messageIds, @Param("userId") Long userId);
}