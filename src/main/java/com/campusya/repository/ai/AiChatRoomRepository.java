package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AiChatRoomRepository extends JpaRepository<AiChatRoom, Long> {
    
    // 내 채팅방 목록 조회 (최신 업데이트순 정렬)
    Page<AiChatRoom> findAllByUserOrderByUpdatedAtDesc(User user, Pageable pageable);
}