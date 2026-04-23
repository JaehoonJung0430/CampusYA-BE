package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.PetitionListQueryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PetitionRepositoryCustom {
    /**
     * [최적화] QueryDSL 기반 동적 필터링 및 DTO 프로젝션 조회
     */
    Page<PetitionListQueryDto> searchPetitionsOptimized(
            List<Long> campusIds,
            String keyword,
            PetitionStatus status,
            PetitionCategory category,
            Pageable pageable
    );
}