package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiChatRoomRepository extends JpaRepository<AiChatRoom, Long> {
    
    // [기존] findAllByUserOrderByUpdatedAtDesc -> [삭제]

    // [변경] 고정된 방(IsPinned=true)이 먼저 오고, 그 안에서 최신순 정렬
    // (True가 1, False가 0으로 취급되므로 Desc하면 True가 위로 옴)
    Page<AiChatRoom> findAllByUserOrderByIsPinnedDescUpdatedAtDesc(User user, Pageable pageable);
}