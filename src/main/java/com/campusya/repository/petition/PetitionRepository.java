package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PetitionRepository extends JpaRepository<Petition, Long> {

    // 1. 목록 조회 (기존 유지)
    Page<Petition> findAllByCampusId(Long campusId, Pageable pageable);
    Page<Petition> findAllByCampusIdAndStatus(Long campusId, PetitionStatus status, Pageable pageable);
    Page<Petition> findAllByCampusIdAndCategory(Long campusId, PetitionCategory category, Pageable pageable);
    Page<Petition> findAllByCampusIdAndStatusAndCategory(Long campusId, PetitionStatus status, PetitionCategory category, Pageable pageable);

    // 2. 관리자/일반 검색 (JPQL - 기존 유지)
    @Query("SELECT p FROM Petition p " +
            "WHERE p.campus.id = :campusId " +
            "AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:status IS NULL OR p.status = :status) " +
            "AND (:category IS NULL OR p.category = :category)")
    Page<Petition> searchPetitions(@Param("campusId") Long campusId, 
                                   @Param("keyword") String keyword, 
                                   @Param("status") PetitionStatus status, 
                                   @Param("category") PetitionCategory category, 
                                   Pageable pageable);

    // 3. 만료 조회 (기존 유지)
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);

    Page<Petition> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // 👇 [신규 1] AI용 Full-Text Search (키워드 검색)
    // 숨김 처리되거나 신고 누적된 글은 제외
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id = :campusId " +
            "AND (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND p.is_hidden = false " +
            "ORDER BY p.petition_id DESC LIMIT 5",
            nativeQuery = true)
    List<Petition> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 👇 [신규 2] AI용 Vector Search (의미 기반 검색)
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id = :campusId " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_hidden = false " +
            "ORDER BY p.embedding <-> cast(:embedding as vector) LIMIT 4", 
            nativeQuery = true)
    List<Petition> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusId") Long campusId);
}