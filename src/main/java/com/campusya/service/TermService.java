package com.campusya.service;

import com.campusya.dto.term.TermResponseDto;
import java.util.List;
import com.campusya.domain.enums.TermCategory;
import com.campusya.domain.user.User;

public interface TermService {
    // 카테고리를 파라미터로 받아 해당 용도의 약관만 조회
    List<TermResponseDto> getActiveTerms(TermCategory category);

    // Auth 도메인과 청원 도메인에서 공통으로 사용할 카테고리별 약관 검증 로직
    void validateTermAgreements(List<Long> agreedTermIds, TermCategory category);

    // targetId 파라미터 추가 (청원글 ID 등 목적지 추적용)
    void saveTermAgreements(User user, List<Long> agreedTermIds, String ipAddress, String userAgent, Long targetId);
}