package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.enums.AiSourceType; // 👈 추가
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional; // 👈 추가

public interface AiChatRoomRepository extends JpaRepository<AiChatRoom, Long> {
    
    Page<AiChatRoom> findAllByUserOrderByIsPinnedDescUpdatedAtDesc(User user, Pageable pageable);

    // 👇 [신규] 특정 소스와 연결된 방 찾기
    Optional<AiChatRoom> findByUserAndSourceTypeAndSourceId(User user, AiSourceType sourceType, Long sourceId);
}