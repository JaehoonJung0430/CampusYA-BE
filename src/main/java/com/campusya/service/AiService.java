package com.campusya.service;

import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;

public interface AiService {
    AiAskResponseDto askAi(AiAskRequestDto dto);
}