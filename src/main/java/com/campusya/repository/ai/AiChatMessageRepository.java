package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    // [Step 1] 네이티브 쿼리: 재귀(CTE)를 사용해 활성화된 경로의 메시지 ID 리스트만 추출
    @Query(value = """
        WITH RECURSIVE message_tree AS (
            SELECT message_id, parent_message_id
            FROM ai_chat_message
            WHERE message_id = :messageId
            
            UNION ALL
            
            SELECT m.message_id, m.parent_message_id
            FROM ai_chat_message m
            INNER JOIN message_tree t ON t.parent_message_id = m.message_id
        )
        SELECT message_id FROM message_tree
    """, nativeQuery = true)
    List<Long> findActivePathIdsByLatestMessageId(@Param("messageId") Long messageId);

    // [Step 2] JPQL: 위에서 찾은 ID들을 기반으로 로그(GenerationLog)까지 Fetch Join으로 한 번에 조회
    @Query("SELECT DISTINCT m FROM AiChatMessage m LEFT JOIN FETCH m.generationLogs WHERE m.id IN :ids ORDER BY m.createdAt DESC")
    List<AiChatMessage> findMessagesWithLogsByIds(@Param("ids") List<Long> ids);

    // 문맥 구성용 쿼리 (제한된 깊이까지만 탐색)
    @Query(value = """
        WITH RECURSIVE message_tree AS (
            SELECT message_id, chat_room_id, parent_message_id, role, content, created_at, 1 AS depth
            FROM ai_chat_message
            WHERE message_id = :messageId
            
            UNION ALL
            
            SELECT m.message_id, m.chat_room_id, m.parent_message_id, m.role, m.content, m.created_at, t.depth + 1
            FROM ai_chat_message m
            INNER JOIN message_tree t ON t.parent_message_id = m.message_id
            WHERE t.depth < :limitDepth
        )
        SELECT * FROM message_tree ORDER BY depth DESC
    """, nativeQuery = true)
    List<AiChatMessage> findAncestorsByMessageId(@Param("messageId") Long messageId, @Param("limitDepth") int limitDepth);

    // 방의 가장 최신 메시지 조회
    Optional<AiChatMessage> findFirstByChatRoomOrderByCreatedAtDesc(AiChatRoom chatRoom);
}