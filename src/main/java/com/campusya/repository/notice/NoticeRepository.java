package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.dto.ai.VectorSearchResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // 1. 목록 조회
    Page<Notice> findAllByCampusIdIn(List<Long> campusIds, Pageable pageable);

    // 2. 검색
    Page<Notice> findAllByCampusIdInAndTitleContainingIgnoreCase(List<Long> campusIds, String title, Pageable pageable);

    // 3. 홈 화면용 최신 공지 5개
    List<Notice> findTop5ByCampusIdInOrderByCreatedAtDesc(List<Long> campusIds);

    // Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.viewCount = n.viewCount + 1 WHERE n.id = :noticeId")
    void incrementViewCount(@Param("noticeId") Long noticeId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.scrapCount = n.scrapCount + 1 WHERE n.id = :noticeId")
    void incrementScrapCount(@Param("noticeId") Long noticeId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notice n SET n.scrapCount = n.scrapCount - 1 WHERE n.id = :noticeId")
    void decrementScrapCount(@Param("noticeId") Long noticeId);

    // 4. AI Native Query (FTS)
    @Query(value = """
        SELECT * FROM notice n
        WHERE n.campus_id IN (:campusIds)
        AND to_tsvector('simple', COALESCE(n.title, '') || ' ' || COALESCE(n.content, '')) @@ to_tsquery('simple', :keyword)
        LIMIT 10
        """, nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // 5. AI Vector Query
    @Query(value = """
        SELECT n.notice_id AS id, (n.embedding <-> CAST(:vectorStr AS vector)) AS distance
        FROM notice n
        WHERE n.campus_id IN (:campusIds)
        ORDER BY distance ASC
        LIMIT 20
        """, nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("vectorStr") String vectorStr, @Param("campusIds") List<Long> campusIds);
    
    // [Sprint 3] 1. 카테고리 목록 조회
    @Query("SELECT DISTINCT n.category FROM Notice n " +
           "WHERE n.campus.id IN :campusIds " +
           "AND n.category IS NOT NULL " +
           "AND (" +
           "  (:departmentId IS NULL AND n.department IS NULL) OR " +
           "  (n.department.id = :departmentId)" +
           ") " +
           "ORDER BY n.category ASC")
    List<String> findDistinctCategories(@Param("campusIds") List<Long> campusIds, 
                                        @Param("departmentId") Long departmentId);

    // [Sprint 3] 2. 통합 검색 및 목록 조회 (다중 카테고리 필터)
    // categories가 NULL이면 전체 조회
    // categories가 값이 있으면 IN (...) 조건으로 조회
    @Query("SELECT n FROM Notice n " +
           "WHERE n.campus.id IN :campusIds " +
           "AND (" +
           "  (:departmentId IS NULL AND n.department IS NULL) OR " +
           "  (n.department.id = :departmentId)" +
           ") " +
           "AND (:categories IS NULL OR n.category IN :categories) " +
           "AND (:keyword IS NULL OR LOWER(n.title) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))")
    Page<Notice> searchNotices(
            @Param("campusIds") List<Long> campusIds,
            @Param("departmentId") Long departmentId,
            @Param("categories") List<String> categories, // 👈 List로 변경됨
            @Param("keyword") String keyword,
            Pageable pageable
    );
}