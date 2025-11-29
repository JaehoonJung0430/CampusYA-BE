package com.campusya.repository.notice;

import com.campusya.domain.notice.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // 1. [기존] HomeService용 (Top 5는 최신순 고정이 맞음 -> 유지)
    List<Notice> findTop5ByCampusIdOrderByCreatedAtDesc(Long campusId);

    // 2. [기존] AI Service용 (유지)
    @Query(value = "SELECT n.* FROM notice n " +
            "WHERE (to_tsvector('simple', coalesce(title,'')) || ' ' || to_tsvector('simple', coalesce(summary,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND campus_id = :campusId",
            nativeQuery = true)
    List<Notice> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 👇 [수정] 강제 정렬 제거 (OrderByCreatedAtDesc 삭제)
    // 이제 Pageable에 담긴 정렬 조건(LATEST, POPULAR 등)이 적용됩니다.
    Page<Notice> findAllByCampusId(Long campusId, Pageable pageable);

    // 👇 [수정] 강제 정렬 제거 (OrderByCreatedAtDesc 삭제)
    Page<Notice> findAllByCampusIdAndTitleContainingIgnoreCase(Long campusId, String title, Pageable pageable);

    // [신규] 벡터 검색 (유사도 순 정렬)
    // embedding 컬럼이 NULL이 아닌 것 중에서 가장 가까운 순서대로 조회
    @Query(value = "SELECT * FROM notice n " +
                   "WHERE n.campus_id = :campusId AND n.embedding IS NOT NULL " +
                   "ORDER BY n.embedding <-> cast(:embedding as vector) LIMIT 4", nativeQuery = true)
    List<Notice> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusId") Long campusId);
}