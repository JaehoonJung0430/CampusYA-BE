package com.campusya.service.impl;

import com.campusya.dto.term.TermResponseDto;
import com.campusya.repository.term.TermRepository;
import com.campusya.service.TermService;
import com.campusya.domain.enums.TermCategory;
import com.campusya.domain.term.Term;
import com.campusya.domain.term.UserTermAgreement;
import com.campusya.domain.user.User;
import com.campusya.repository.term.UserTermAgreementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TermServiceImpl implements TermService {

    private final TermRepository termRepository;
    private final UserTermAgreementRepository userTermAgreementRepository;

    @Override
    public List<TermResponseDto> getActiveTerms(TermCategory category) {
        return termRepository.findAllByIsActiveTrueAndCategoryOrderByDisplayOrderAsc(category).stream()
                .map(term -> TermResponseDto.builder()
                        .termId(term.getId())
                        .title(term.getTitle())
                        .content(term.getContent())
                        .linkUrl(term.getLinkUrl())
                        .isRequired(term.getIsRequired())
                        .version(term.getVersion())
                        .build())
                .collect(Collectors.toList());
    }

    // AuthServiceImpl에 있던 검증 로직을 도메인 공통 로직으로 이동 (카테고리 방어 로직 적용)
    @Override
    public void validateTermAgreements(List<Long> agreedTermIds, TermCategory category) {
        if (agreedTermIds == null || agreedTermIds.isEmpty()) {
            throw new IllegalArgumentException("약관 동의 내역이 없습니다.");
        }

        // 요청된 도메인(카테고리)의 활성 약관만 가져와서 필수 여부 검증 (회원가입에 청원 약관이 검증되는 현상 차단)
        List<Term> allActiveTerms = termRepository.findAllByIsActiveTrueAndCategoryOrderByDisplayOrderAsc(category);
        Set<Long> validTermIds = allActiveTerms.stream().map(Term::getId).collect(Collectors.toSet());

        for (Long requestedId : agreedTermIds) {
            if (!validTermIds.contains(requestedId)) {
                throw new IllegalArgumentException("해당 서비스에서 유효하지 않거나 비활성화된 약관 ID가 포함되어 있습니다: " + requestedId);
            }
        }

        Set<Long> agreedIdsSet = new HashSet<>(agreedTermIds);
        for (Term term : allActiveTerms) {
            if (term.getIsRequired() && !agreedIdsSet.contains(term.getId())) {
                throw new IllegalArgumentException("필수 약관에 동의해야 합니다: " + term.getTitle());
            }
        }
    }

    // AuthServiceImpl에 있던 DB 저장 로직을 도메인 공통 로직으로 이동
    @Override
    @Transactional
    public void saveTermAgreements(User user, List<Long> agreedTermIds, String ipAddress, String userAgent, Long targetId) {
        List<Term> terms = termRepository.findAllById(agreedTermIds);
        
        List<UserTermAgreement> agreements = terms.stream()
                .map(term -> UserTermAgreement.builder()
                        .user(user)
                        .term(term)
                        .ipAddress(ipAddress)
                        .userAgent(userAgent)
                        .targetId(targetId)
                        .build())
                .toList();
                
        userTermAgreementRepository.saveAll(agreements);
        log.info("User(ID:{}) 약관 동의 이력 {}건 저장 완료 (TargetID: {})", user.getId(), agreements.size(), targetId);
    }
}