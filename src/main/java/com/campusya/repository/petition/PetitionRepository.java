package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying; // 👈 추가
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PetitionRepository extends JpaRepository<Petition, Long> {

    // 1. 목록 조회
    Page<Petition> findAllByCampusId(Long campusId, Pageable pageable);
    Page<Petition> findAllByCampusIdAndStatus(Long campusId, PetitionStatus status, Pageable pageable);
    Page<Petition> findAllByCampusIdAndCategory(Long campusId, PetitionCategory category, Pageable pageable);
    Page<Petition> findAllByCampusIdAndStatusAndCategory(Long campusId, PetitionStatus status, PetitionCategory category, Pageable pageable);

    // 2. 검색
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

    // 3. 만료 조회
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);

    Page<Petition> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // 4. AI FTS 검색
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id = :campusId " +
            "AND (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND p.is_hidden = false " +
            "ORDER BY p.petition_id DESC LIMIT 5",
            nativeQuery = true)
    List<Petition> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 5. AI Vector 검색
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id = :campusId " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_hidden = false " +
            "ORDER BY p.embedding <-> cast(:embedding as vector) LIMIT 4", 
            nativeQuery = true)
    List<Petition> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusId") Long campusId);

    // 👇 [신규] Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.viewCount = p.viewCount + 1 WHERE p.id = :petitionId")
    void incrementViewCount(@Param("petitionId") Long petitionId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.signatureCount = p.signatureCount + 1 WHERE p.id = :petitionId")
    void incrementSignatureCount(@Param("petitionId") Long petitionId);
}