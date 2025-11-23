package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory; // 👈 추가
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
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

    // 1. 목록 조회 (필터링) - 동적 쿼리 대신 메서드로 처리 (MVP)
    // (query가 없을 때)
    Page<Petition> findAllByCampusId(Long campusId, Pageable pageable);
    Page<Petition> findAllByCampusIdAndStatus(Long campusId, PetitionStatus status, Pageable pageable);
    Page<Petition> findAllByCampusIdAndCategory(Long campusId, PetitionCategory category, Pageable pageable); // 👈 Enum
    Page<Petition> findAllByCampusIdAndStatusAndCategory(Long campusId, PetitionStatus status, PetitionCategory category, Pageable pageable); // 👈 Enum

    // 2. 검색 (query가 있을 때) - 제목+내용 검색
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


    // 3. 인기 청원 (Top 3) - 캠퍼스별 & 진행중인 것만
    @Query("SELECT p FROM Petition p WHERE p.campus.id = :campusId AND p.status = 'ONGOING' ORDER BY p.signatureCount DESC")
    List<Petition> findTop3ByCampusIdOrderBySignatureCountDesc(@Param("campusId") Long campusId, Pageable pageable); // Limit은 Pageable로 처리

    // 4. 배치용 만료 조회
    @Query("SELECT p FROM Petition p WHERE p.status = 'ONGOING' AND p.endDate < :now")
    List<Petition> findExpiredPetitions(@Param("now") LocalDateTime now);
}