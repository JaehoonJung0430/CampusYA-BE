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

    // Atomic Updates (JPQL - Entity Field Name 'id' 사용)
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
        AND to_tsvector('simple', n.title || ' ' || n.content) @@ plainto_tsquery('simple', :keyword)
        LIMIT 10
        """, nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // 5. AI Vector Query (수정됨)
    // - Entity 대신 ID와 Distance만 조회
    // - LIMIT 20으로 확장 (Recency 반영을 위해 후보군 확보)
    @Query(value = """
        SELECT n.notice_id AS id, (n.embedding <-> CAST(:vectorStr AS vector)) AS distance
        FROM notice n
        WHERE n.campus_id IN (:campusIds)
        ORDER BY distance ASC
        LIMIT 20
        """, nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("vectorStr") String vectorStr, @Param("campusIds") List<Long> campusIds);
    
    // 1. [신규] 카테고리 목록 조회 (중복 제거, 해당 캠퍼스 글만)
    @Query("SELECT DISTINCT n.category FROM Notice n WHERE n.campus.id IN :campusIds AND n.category IS NOT NULL ORDER BY n.category ASC")
    List<String> findDistinctCategoriesByCampusIdIn(@Param("campusIds") List<Long> campusIds);

    // 2. [신규] 통합 검색 (캠퍼스 + 카테고리 + 검색어)
    // 🔴 [수정] CAST(:keyword AS string) 추가하여 PostgreSQL 타입 추론 오류 해결
    @Query("SELECT n FROM Notice n " +
           "WHERE n.campus.id IN :campusIds " +
           "AND (:category IS NULL OR n.category = :category) " +
           "AND (:keyword IS NULL OR LOWER(n.title) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))")
    Page<Notice> searchNotices(
            @Param("campusIds") List<Long> campusIds,
            @Param("category") String category,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}