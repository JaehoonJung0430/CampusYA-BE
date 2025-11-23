package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.notice.NoticeScrap;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page; // 👈 추가
import org.springframework.data.domain.Pageable; // 👈 추가
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query; // 👈 추가
import org.springframework.data.repository.query.Param; // 👈 추가
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NoticeScrapRepository extends JpaRepository<NoticeScrap, Long> {
    Optional<NoticeScrap> findByNoticeAndUser(Notice notice, User user);
    boolean existsByNoticeAndUser(Notice notice, User user);

    // 👇 [추가] 내가 스크랩한 공지사항 목록 조회 (최신 스크랩한 순서대로)
    // NoticeScrap 엔티티를 통해 Notice 엔티티까지 한 번에 가져옵니다.
    @Query("SELECT ns.notice FROM NoticeScrap ns " +
           "WHERE ns.user = :user " +
           "ORDER BY ns.createdAt DESC")
    Page<Notice> findScrappedNoticesByUser(@Param("user") User user, Pageable pageable);
}