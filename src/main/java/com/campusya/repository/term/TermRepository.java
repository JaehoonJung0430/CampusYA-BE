package com.campusya.repository.term;

import com.campusya.domain.term.Term;
import org.springframework.data.jpa.repository.JpaRepository;
import com.campusya.domain.enums.TermCategory;
import java.util.List;

public interface TermRepository extends JpaRepository<Term, Long> {
    
    // 정렬 기준을 Id 순서가 아닌 명시적인 display_order 순서로 변경
    List<Term> findAllByIsActiveTrueAndCategoryOrderByDisplayOrderAsc(TermCategory category);
    
    // 현재 활성화된 필수 약관만 조회 (검증용)
    List<Term> findAllByIsRequiredTrueAndIsActiveTrue();
}