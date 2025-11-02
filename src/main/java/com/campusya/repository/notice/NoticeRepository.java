package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // [기존] HomeService에서 사용
    List<Notice> findTop5ByCampusIdOrderByCreatedAtDesc(Long campusId);

    // [기존] AI Service에서 사용
    @Query(value = "SELECT * FROM notice " +
                   "WHERE (to_tsvector('simple', coalesce(title,'')) || ' ' || to_tsvector('simple', coalesce(content,''))) " +
                   "@@ plainto_tsquery('simple', :keyword) " +
                   "AND campus_id = :campusId",
           nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 👇 [추가] NoticeService의 '일반 목록 조회'용
    Page<Notice> findAllByCampusIdOrderByCreatedAtDesc(Long campusId, Pageable pageable);

    // 👇 [추가] NoticeService의 '제목 검색 조회'용
    Page<Notice> findAllByCampusIdAndTitleContainingIgnoreCaseOrderByCreatedAtDesc(Long campusId, String title, Pageable pageable);
}