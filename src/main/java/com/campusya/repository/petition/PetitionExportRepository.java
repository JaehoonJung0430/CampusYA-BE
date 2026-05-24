package com.campusya.repository.petition;

import com.campusya.domain.petition.PetitionExport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PetitionExportRepository extends JpaRepository<PetitionExport, Long> {
    // 향후 어드민 화면에서 특정 청원의 추출 이력을 조회할 때 사용할 수 있습니다.
    // List<PetitionExport> findByPetitionIdOrderByCreatedAtDesc(Long petitionId);
}