package com.campusya.service.impl;

import com.campusya.dto.term.TermResponseDto;
import com.campusya.repository.term.TermRepository;
import com.campusya.service.TermService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TermServiceImpl implements TermService {

    private final TermRepository termRepository;

    @Override
    public List<TermResponseDto> getActiveTerms() {
        return termRepository.findAllByIsActiveTrueOrderByDisplayOrderAsc().stream()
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
}