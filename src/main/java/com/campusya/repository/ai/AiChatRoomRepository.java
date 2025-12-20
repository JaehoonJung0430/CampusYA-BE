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

    // 제목만 부분 업데이트 (동시성 문제 해결)
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AiChatRoom r SET r.title = :title WHERE r.id = :id")
    void updateTitleById(@Param("id") Long id, @Param("title") String title);

    // 요약만 부분 업데이트 (동시성 문제 해결)
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AiChatRoom r SET r.summary = :summary WHERE r.id = :id")
    void updateSummaryById(@Param("id") Long id, @Param("summary") String summary);
}