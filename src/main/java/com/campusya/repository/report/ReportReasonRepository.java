package com.campusya.repository.report;

import com.campusya.domain.report.ReportReason;
import com.campusya.domain.enums.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportReasonRepository extends JpaRepository<ReportReason, Long> {
    
    // [수정] 타겟 타입이 일치하고 && 활성화된(Active=true) 사유만 조회
    List<ReportReason> findAllByTargetTypeAndIsActiveTrue(ReportTargetType targetType);

    // [수정] 전체 조회 시에도 활성화된 것만 조회
    List<ReportReason> findAllByIsActiveTrue();
}