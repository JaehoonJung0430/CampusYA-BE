package com.campusya.service;

import com.campusya.dto.term.TermResponseDto;
import java.util.List;

public interface TermService {
    List<TermResponseDto> getActiveTerms();
}