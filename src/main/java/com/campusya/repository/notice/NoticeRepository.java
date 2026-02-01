package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.dto.ai.VectorSearchResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.NonNull;

import java.util.List;
import java.util.Optional;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // [Fix] 상세 조회 시 Department 함께 조회 (N+1 방지)
    @Override
    @EntityGraph(attributePaths = {"department"})
    @NonNull
    Optional<Notice> findById(@NonNull Long id);

    // 1. 목록 조회
    @EntityGraph(attributePaths = {"department"})
    Page<Notice> findAllByCampusIdIn(List<Long> campusIds, Pageable pageable);

    // 2. 검색
    @EntityGraph(attributePaths = {"department"})
    Page<Notice> findAllByCampusIdInAndTitleContainingIgnoreCase(List<Long> campusIds, String title, Pageable pageable);

    // 3. 홈 화면용 최신 공지 5개
    // [Fix] HomeService에서 발생한 LazyInitializationException 해결을 위해 EntityGraph 추가
    @EntityGraph(attributePaths = {"department"})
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
    // Native Query는 엔티티 매핑 시 Lazy Loading 이슈가 발생할 수 있으나, 
    // 현재 로직상 AI 검색 결과는 DTO 변환 시 department를 깊게 쓰지 않거나, 필요 시 2차 조회가 일어날 수 있음.
    // 우선순위가 낮아 기존 유지.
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
    
    // 1. 카테고리 목록 조회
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

    // [Fix] 2. 통합 검색 및 목록 조회 (JOIN FETCH 추가)
    // Department 정보를 함께 가져와야 DTO 변환 시 에러가 나지 않습니다.
    @Query("SELECT n FROM Notice n " +
           "LEFT JOIN FETCH n.department " + // 👈 FETCH JOIN 추가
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
            @Param("categories") List<String> categories,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}