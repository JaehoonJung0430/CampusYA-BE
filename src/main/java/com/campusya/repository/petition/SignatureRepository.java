package com.campusya.repository.petition;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SignatureRepository extends JpaRepository<Signature, Long> {
    
    boolean existsByPetitionAndUser(Petition petition, User user);
    
    long countByPetition(Petition petition);

    @Query("SELECT s.petition FROM Signature s WHERE s.user = :user ORDER BY s.createdAt DESC")
    Page<Petition> findPetitionsSignedByUser(@Param("user") User user, Pageable pageable);

    // 👇 [수정] 기존 '공개만 조회(IsPublicTrue)' -> '전체 조회'로 변경
    // 비공개 서명도 목록에 포함시켜야 하므로 조건 없이 정렬만 수행합니다.
    Page<Signature> findByPetitionOrderByCreatedAtDesc(Petition petition, Pageable pageable);
}