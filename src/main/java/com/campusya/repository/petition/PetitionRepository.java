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

    // 3. 만료 조회
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);

    // 🚀 [수정 포인트 1] clearAutomatically 속성 제거 (기본값 false)
    // UPDATE 후 1차 캐시(Persistence Context)를 비우지 않도록 하여
    // 조회 로직에서 Entity가 준영속(Detached) 상태로 빠져 Lazy Loading이 실패하는 것을 방지합니다.
    // flushAutomatically = true를 통해 업데이트 쿼리가 DB에 즉시 반영되도록 보장합니다.
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Petition p SET p.viewCount = p.viewCount + 1 WHERE p.id = :petitionId")
    void incrementViewCount(@Param("petitionId") Long petitionId);

    // 🚀 [수정 포인트 2] 동등한 이유로 서명수 증가 쿼리도 영속성 컨텍스트를 보호하도록 수정
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Petition p SET p.signatureCount = p.signatureCount + 1 WHERE p.id = :petitionId")
    void incrementSignatureCount(@Param("petitionId") Long petitionId);

    // Pageable의 정렬 조건을 존중하는 메서드 (정렬이 하드코딩되지 않음)
    Page<Petition> findAllByUser(User user, Pageable pageable);

    // (2) AI RAG용: FTS 키워드 검색
    @Query(value = "SELECT * FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND to_tsvector('simple', COALESCE(p.title, '') || ' ' || COALESCE(p.content, '')) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND p.is_hidden = false " +
            "ORDER BY p.petition_id DESC LIMIT 10", 
            nativeQuery = true)
    List<Petition> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // (3) AI RAG용: 벡터 유사도 검색 
    @Query(value = "SELECT p.petition_id AS id, (p.embedding <-> cast(:embedding as vector)) AS distance " +
            "FROM petition p " +
            "WHERE p.campus_id IN (:campusIds) " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_hidden = false " +
            "ORDER BY distance ASC LIMIT 20", 
            nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusIds") List<Long> campusIds);
}