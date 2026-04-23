package com.campusya.dto.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * [최적화] 청원 목록 조회 전용 DTO
 * * 데이터베이스에서 Entity 전체를 가져오지 않고 (Over-fetching 방지)
 * 목록 화면에 딱 필요한 필드와 썸네일 URL, 미리보기만 매핑하여 메모리 사용량을 최소화합니다.
 */
@Getter
@AllArgsConstructor
public class PetitionListQueryDto {
    private Long petitionId;
    private String title;
    private String preview; // 프론트엔드 목록 노출용 (DB에서 100자만 잘라서 가져옴)
    private PetitionCategory category;
    private PetitionStatus status;
    private Integer signatureCount;
    private Integer signatureGoal;
    private LocalDateTime createdAt;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String thumbnailUrl; // N+1 없이 JOIN으로 한 번에 가져올 썸네일
}