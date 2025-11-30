package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying; // 👈 추가
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // 1. HomeService용
    List<Notice> findTop5ByCampusIdOrderByCreatedAtDesc(Long campusId);

    // 2. AI FTS 검색
    @Query(value = "SELECT n.* FROM notice n " +
            "WHERE (to_tsvector('simple', coalesce(title,'')) || ' ' || to_tsvector('simple', coalesce(summary,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND campus_id = :campusId",
            nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 3. 목록 조회
    Page<Notice> findAllByCampusId(Long campusId, Pageable pageable);

    // 4. 검색
    Page<Notice> findAllByCampusIdAndTitleContainingIgnoreCase(Long campusId, String title, Pageable pageable);

    // 5. AI 벡터 검색
    @Query(value = "SELECT * FROM notice n " +
                   "WHERE n.campus_id = :campusId AND n.embedding IS NOT NULL " +
                   "ORDER BY n.embedding <-> cast(:embedding as vector) LIMIT 4", nativeQuery = true)
    List<Notice> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusId") Long campusId);

    // 👇 [신규] Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.viewCount = n.viewCount + 1 WHERE n.id = :noticeId")
    void incrementViewCount(@Param("noticeId") Long noticeId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.scrapCount = n.scrapCount + 1 WHERE n.id = :noticeId")
    void incrementScrapCount(@Param("noticeId") Long noticeId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.scrapCount = n.scrapCount - 1 WHERE n.id = :noticeId AND n.scrapCount > 0")
    void decrementScrapCount(@Param("noticeId") Long noticeId);
}