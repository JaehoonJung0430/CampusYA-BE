package com.campusya.repository.report;

import com.campusya.domain.report.ReportReason;
import com.campusya.domain.enums.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportReasonRepository extends JpaRepository<ReportReason, Long> {
    
    // [기존] 타겟 타입이 일치하고 && 활성화된(Active=true) 사유만 조회
    // (이 쿼리는 기존 로직 유지를 위해 남겨둡니다. 필요시 Deprecated 처리 가능)
    List<ReportReason> findAllByTargetTypeAndIsActiveTrue(ReportTargetType targetType);

    // [기존] 전체 조회 시에도 활성화된 것만 조회
    // (이 쿼리는 기존 로직 유지를 위해 남겨둡니다.)
    List<ReportReason> findAllByIsActiveTrue();

    // 👇 [추가] 계층(Tree) 구조 조회를 위한 메서드
    // 대분류(level=1)만 조회합니다. (소분류는 DTO 변환 시 지연 로딩으로 가져옵니다)
    List<ReportReason> findAllByTargetTypeAndLevelAndIsActiveTrue(ReportTargetType targetType, Integer level);

    // 👇 [추가] 전체 조회 시 계층 구조 조회를 위한 메서드 (targetType 파라미터가 없을 때 사용)
    List<ReportReason> findAllByLevelAndIsActiveTrue(Integer level);
}