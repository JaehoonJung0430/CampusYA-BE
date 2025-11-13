// src/main/java/com/campusya/service/AiService.java
package com.campusya.service;

import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import com.campusya.dto.ai.RandomGreetingResponseDto; // 👈 [신규]
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AiService {
    AiAskResponseDto askAi(AiAskRequestDto dto);

    Page<AiHistoryResponseDto> getAiHistory(Pageable pageable);
    
    /**
     * [신규] 현재 유저의 캠퍼스에 맞는 랜덤 인사말과 홈 캐릭터 이미지를 반환합니다.
     */
    RandomGreetingResponseDto getRandomGreeting();
}