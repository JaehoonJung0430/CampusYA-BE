package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.campusya.dto.ai.VectorSearchResult;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PetitionRepository extends JpaRepository<Petition, Long> {

    // 1. 목록 조회 (List<Long> 지원 - 원본 유지)
    Page<Petition> findAllByCampusIdIn(List<Long> campusIds, Pageable pageable);
    Page<Petition> findAllByCampusIdInAndStatus(List<Long> campusIds, PetitionStatus status, Pageable pageable);
    Page<Petition> findAllByCampusIdInAndCategory(List<Long> campusIds, PetitionCategory category, Pageable pageable);
    Page<Petition> findAllByCampusIdInAndStatusAndCategory(List<Long> campusIds, PetitionStatus status, PetitionCategory category, Pageable pageable);

    // 2. 검색 (JPQL IN 절 - 원본 유지)
    @Query("SELECT p FROM Petition p " +
            "WHERE p.campus.id IN :campusIds " +
            "AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:status IS NULL OR p.status = :status) " +
            "AND (:category IS NULL OR p.category = :category)")
    Page<Petition> searchPetitions(@Param("campusIds") List<Long> campusIds, 
                                   @Param("keyword") String keyword, 
                                   @Param("status") PetitionStatus status, 
                                   @Param("category") PetitionCategory category, 
                                   @Param("pageable") Pageable pageable);

    // 3. 만료 조회 (스케줄러용 - 원본 유지)
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);

    // Atomic Updates (원본 유지 - clearAutomatically 포함)
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.viewCount = p.viewCount + 1 WHERE p.id = :petitionId")
    void incrementViewCount(@Param("petitionId") Long petitionId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.signatureCount = p.signatureCount + 1 WHERE p.id = :petitionId")
    void incrementSignatureCount(@Param("petitionId") Long petitionId);

    // 👇 [추가] 여기서부터는 컴파일 에러 해결을 위해 꼭 필요한 메서드입니다.
    
    // (1) 마이페이지용: 내가 작성한 청원 조회
    Page<Petition> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // (2) AI RAG용: FTS 키워드 검색
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND p.is_hidden = false " +
            "ORDER BY p.petition_id DESC LIMIT 10", // LIMIT 확장
            nativeQuery = true)
    List<Petition> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // (3) AI RAG용: 벡터 유사도 검색 (수정됨)
    @Query(value = "SELECT p.petition_id AS id, (p.embedding <-> cast(:embedding as vector)) AS distance " +
            "FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_hidden = false " +
            "ORDER BY distance ASC LIMIT 20", // LIMIT 확장
            nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusIds") List<Long> campusIds);
}