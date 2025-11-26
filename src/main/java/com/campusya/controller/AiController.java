package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.ai.*;
import com.campusya.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "AI", description = "AI 채팅(v2) API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    // --- 채팅방 관리 ---

    @Operation(summary = "내 채팅방 목록 조회", description = "나의 채팅방 목록을 최신순으로 조회합니다.")
    @GetMapping("/chat-rooms")
    public ResponseEntity<Page<AiChatRoomResponseDto>> getMyChatRooms(@ParameterObject Pageable pageable) {
        return ResponseEntity.ok(aiService.getMyChatRooms(pageable));
    }

    // --- 메시지 ---

    @Operation(summary = "AI와 대화하기 (방 생성/메시지 전송 통합)", 
               description = "**[새 채팅]** `roomId`를 `null`로 보내면 새 방을 만들고 답변합니다.\n" +
                             "**[이어하기]** `roomId`를 넣어서 보내면 해당 방에서 대화를 이어갑니다.")
    @PostMapping("/chat") // 👈 깔끔한 URL
    public ResponseEntity<AiChatMessageResponseDto> chat(@RequestBody @Validated AiAskRequestDto dto) {
        return ResponseEntity.ok(aiService.chat(dto));
    }

    @Operation(summary = "채팅 내역 조회", description = "특정 채팅방의 과거 대화 내용을 조회합니다.")
    @GetMapping("/chat-rooms/{roomId}/messages")
    public ResponseEntity<Page<AiChatMessageResponseDto>> getChatMessages(
            @PathVariable Long roomId,
            @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(aiService.getChatMessages(roomId, pageable));
    }

    // --- 유틸리티 ---
    
    @Operation(summary = "랜덤 인사말/캐릭터 조회", description = "앱 실행 시 보여줄 랜덤 인사말과 캐릭터 이미지를 반환합니다.")
    @GetMapping("/random-greeting")
    public ResponseEntity<RandomGreetingResponseDto> getRandomGreeting() {
        return ResponseEntity.ok(aiService.getRandomGreeting());
    }
}