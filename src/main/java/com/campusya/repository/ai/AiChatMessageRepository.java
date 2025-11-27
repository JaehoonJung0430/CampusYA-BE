package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    // 채팅방의 메시지 내역 조회 (최신순 -> 프론트에서 뒤집어서 사용하거나, 로직에서 처리)
    // 보통 채팅은 과거->최신 순으로 보지만, 페이징은 최신->과거로 가져오는 게 일반적입니다.
    Page<AiChatMessage> findAllByChatRoomOrderByCreatedAtDesc(AiChatRoom chatRoom, Pageable pageable);

    // 문맥(Context) 구성을 위해 최근 N개 메시지 가져오기 (토큰 절약용)
    List<AiChatMessage> findTop4ByChatRoomOrderByCreatedAtDesc(AiChatRoom chatRoom);
}