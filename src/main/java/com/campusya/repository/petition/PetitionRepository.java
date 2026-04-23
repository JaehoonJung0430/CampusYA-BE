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
public interface PetitionRepository extends JpaRepository<Petition, Long>, PetitionRepositoryCustom {

    // ❌ [삭제 대상] 기존의 비효율적인 동적 쿼리 메서드들 (findAllBy... 등) 및 searchPetitions 메서드는 이제 불필요하므로 삭제하셔도 됩니다.
    // QueryDSL을 적용한 searchPetitionsOptimized 메서드 하나로 모두 통합됩니다.

    // 3. 만료 조회
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);

    // Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.viewCount = p.viewCount + 1 WHERE p.id = :petitionId")
    void incrementViewCount(@Param("petitionId") Long petitionId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Petition p SET p.signatureCount = p.signatureCount + 1 WHERE p.id = :petitionId")
    void incrementSignatureCount(@Param("petitionId") Long petitionId);

    // (1) 마이페이지용
    Page<Petition> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // (2) AI RAG용: FTS 키워드 검색
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND to_tsvector('simple', COALESCE(p.title, '') || ' ' || COALESCE(p.content, '')) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND p.is_hidden = false " +
            "ORDER BY p.petition_id DESC LIMIT 10", 
            nativeQuery = true)
    List<Petition> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // (3) AI RAG용: 벡터 유사도 검색 (벡터 컬럼을 분리했다면 이 메서드도 수정 대상입니다)
    @Query(value = "SELECT p.petition_id AS id, (p.embedding <-> cast(:embedding as vector)) AS distance " +
            "FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_hidden = false " +
            "ORDER BY distance ASC LIMIT 20", 
            nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusIds") List<Long> campusIds);
}