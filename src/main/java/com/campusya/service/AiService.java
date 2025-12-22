package com.campusya.service;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface AiService {

    AiAskResponseDto chat(AiAskRequestDto dto);

    Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable);
    
    Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable);

    RandomGreetingResponseDto getRandomGreeting();

    // [필수] 구현체에 추가된 메서드들 선언
    AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId);

    void toggleChatRoomPin(Long roomId);

    void updateChatRoomTitle(Long roomId, String newTitle);

    List<Double> generateEmbedding(String text);
    
    AiChatRoomCheckResponseDto checkChatRoomBySource(AiSourceType sourceType, Long sourceId);
}