package com.campusya.service;

import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AiService {
    AiAskResponseDto askAi(AiAskRequestDto dto);

    Page<AiHistoryResponseDto> getAiHistory(Pageable pageable);
}