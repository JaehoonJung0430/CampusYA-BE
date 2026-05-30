package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import com.campusya.dto.ai.VectorSearchResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.NonNull;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // [Fix] 단건 조회는 페이징 이슈가 없으므로 FETCH JOIN을 유지하여 성능 최적화
    @Override
    @Query("SELECT n FROM Notice n LEFT JOIN FETCH n.departments WHERE n.id = :id")
    @NonNull
    Optional<Notice> findById(@NonNull @Param("id") Long id);

    // 1. 목록 조회 (BatchSize로 해결)
    Page<Notice> findAllByCampusIdIn(List<Long> campusIds, Pageable pageable);

    // 2. 검색
    Page<Notice> findAllByCampusIdInAndTitleContainingIgnoreCase(List<Long> campusIds, String title, Pageable pageable);

    // 3. 홈 화면용 최신 공지 5개 (LazyInitializationException 및 메모리 페이징 문제 해결)
    // Step 1: ID만 먼저 조회 (Limit 적용)
    @Query("SELECT n.id FROM Notice n WHERE n.campus.id IN :campusIds ORDER BY n.createdAt DESC")
    List<Long> findIdsByCampusIdInOrderByCreatedAtDesc(@Param("campusIds") List<Long> campusIds, Pageable pageable);

    // Step 2: ID로 Fetch Join 조회 (N+1 방지, 즉시 로딩)
    @Query("SELECT DISTINCT n FROM Notice n LEFT JOIN FETCH n.departments WHERE n.id IN :ids ORDER BY n.createdAt DESC")
    List<Notice> findByIdInWithDepartments(@Param("ids") List<Long> ids);

    // Default method to combine steps (HomeService calls this)
    default List<Notice> findTop5ByCampusIdInOrderByCreatedAtDesc(List<Long> campusIds) {
        List<Long> ids = findIdsByCampusIdInOrderByCreatedAtDesc(campusIds, PageRequest.of(0, 5));
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        return findByIdInWithDepartments(ids);
    }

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
    
    // 1. 카테고리 목록 조회 (N:M 대응)
    @Query("SELECT DISTINCT n.category FROM Notice n " +
           "LEFT JOIN n.departments d " +
           "WHERE n.campus.id IN :campusIds " +
           "AND n.category IS NOT NULL " +
           "AND (" +
           "  (:departmentId IS NULL AND n.departments IS EMPTY) OR " +
           "  (d.id = :departmentId)" +
           ") " +
           "ORDER BY n.category ASC")
    List<String> findDistinctCategories(@Param("campusIds") List<Long> campusIds, 
                                        @Param("departmentId") Long departmentId);

    // [Fix] 2. 통합 검색 및 목록 조회 (N:M 대응)
    // FETCH 키워드 제거 (메모리 페이징 방지). 
    // departments 로딩은 BatchFetch가 담당.
    @Query("SELECT DISTINCT n FROM Notice n " +
           "LEFT JOIN n.departments d " + 
           "WHERE n.campus.id IN :campusIds " +
           "AND (" +
           "  (:departmentId IS NULL AND n.departments IS EMPTY) OR " +
           "  (:departmentId IS NOT NULL AND :departmentId IN (SELECT d2.id FROM n.departments d2))" +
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

    // [AI RAG] 3. AI 서비스에서 사용할 FETCH JOIN 조회 (departments 즉시 로딩)
    // 여러 Notice를 조회할 때 departments를 함께 로드하여 LazyInitializationException 방지
    @Query("SELECT DISTINCT n FROM Notice n " +
           "LEFT JOIN FETCH n.departments " +
           "WHERE n.id IN :ids")
    List<Notice> findAllByIdWithDepartments(@Param("ids") List<Long> ids);
}