package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.notice.NoticeScrap;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NoticeScrapRepository extends JpaRepository<NoticeScrap, Long> {
    Optional<NoticeScrap> findByNoticeAndUser(Notice notice, User user);
    boolean existsByNoticeAndUser(Notice notice, User user);

    // [Fix] FETCH JOIN 제거
    // default_batch_fetch_size 설정 덕분에 DTO 변환 시점에 departments 정보를
    // 자동으로 최적화된 쿼리(IN 절)로 가져옵니다. (LazyInitializationException 방지용 트랜잭션 필수)
    @Query("SELECT ns.notice FROM NoticeScrap ns " +
           "WHERE ns.user = :user " +
           "ORDER BY ns.createdAt DESC")
    Page<Notice> findScrappedNoticesByUser(@Param("user") User user, Pageable pageable);
}