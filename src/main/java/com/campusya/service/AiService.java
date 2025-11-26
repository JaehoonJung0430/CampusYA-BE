package com.campusya.service;

import com.campusya.dto.ai.*; // (모두 import)
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AiService {

    // 1. [통합] 메시지 전송 (roomId가 없으면 생성 후 전송)
    AiChatMessageResponseDto chat(AiAskRequestDto dto);

    // 2. 채팅방 목록 조회
    Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable);
    
    // 3. 메시지 내역 조회
    Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable);

    // 4. 유틸리티
    RandomGreetingResponseDto getRandomGreeting();
    
    // (구버전 메서드인 askAi, getAiHistory는 삭제)
}