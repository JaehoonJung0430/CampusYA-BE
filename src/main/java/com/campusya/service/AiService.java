package com.campusya.service;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiService {

    AiAskResponseDto chat(AiAskRequestDto dto);

    Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable);
    
    Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable);

    RandomGreetingResponseDto getRandomGreeting();

    AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId);

    void toggleChatRoomPin(Long roomId);

    void updateChatRoomTitle(Long roomId, String newTitle);

    List<Double> generateEmbedding(String text);
    
    AiChatRoomCheckResponseDto checkChatRoomBySource(AiSourceType sourceType, Long sourceId);

    // [V2 신규 추가] SSE 스트리밍 채팅 메서드
    SseEmitter streamChat(AiStreamRequestDto dto);

    List<String> chunkText(String text, int maxChunkSize);

    void evaluateMessage(Long messageId, AiEvaluationRequestDto dto);
    
    void cancelEvaluation(Long messageId);

    void logInteraction(Long messageId, AiInteractionLogRequestDto dto);

    List<AiTopQuestionResponseDto> getTopQuestions();

    // 청원 동의 서술형 의견 요약 메서드
    // combinedSignatures: 결합된 서술형 의견 리스트 문자열
    // petitionTitle: 청원 제목(맥락 제공용). 출력에 제목 문구를 포함하지 않도록 AI에 명시합니다.
    // petitionContent: 청원 본문(맥락 제공용). 출력에 본문 문구를 포함하지 않도록 AI에 명시합니다.
    String summarizePetitionSignatures(String combinedSignatures, String petitionTitle, String petitionContent);
}