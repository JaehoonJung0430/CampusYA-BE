package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {
    // 모든 공지사항을 생성일자 기준 내림차순(최신순)으로 정렬하여 조회
    List<Notice> findAllByCampusIdOrderByCreatedAtDesc(Long campusId);

    // 👇 [수정] tsquery 대신 plainto_tsquery를 사용합니다.
    @Query(value = "SELECT * FROM notice " +
                   "WHERE (to_tsvector('simple', coalesce(title,'')) || ' ' || to_tsvector('simple', coalesce(content,''))) " +
                   "@@ to_tsquery('simple', :keyword)", // 👈 'plainto_tsquery'에서 변경
           nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword);

    List<Notice> findTop5ByCampusIdOrderByCreatedAtDesc(Long campusId);
}