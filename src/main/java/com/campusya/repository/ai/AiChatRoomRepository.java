package com.campusya.repository.ai;

import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface AiChatRoomRepository extends JpaRepository<AiChatRoom, Long> {

    Page<AiChatRoom> findAllByUserOrderByIsPinnedDescUpdatedAtDesc(User user, Pageable pageable);
    
    Optional<AiChatRoom> findByUserAndSourceTypeAndSourceId(User user, AiSourceType sourceType, Long sourceId);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AiChatRoom r SET r.title = :title WHERE r.id = :id")
    void updateTitleById(@Param("id") Long id, @Param("title") String title);

    // ⚠️ 기존 updateSummaryById는 테이블에서 summary가 제거되었으므로 삭제되었습니다.
    // 비즈니스 로직(AiServiceImpl)에서 해당 메서드 호출 부분을 제거해야 합니다.
}