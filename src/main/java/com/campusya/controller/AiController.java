package com.campusya.controller;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.*;
import com.campusya.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject; // 👈 [복구] ParameterObject
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated; // 👈 [복구] Validated
import org.springframework.web.bind.annotation.*;

import java.util.Map; // 👈 Map 추가됨

@Tag(name = "AI", description = "AI 채팅(v2) API")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    // --- 채팅방 관리 ---

    @Operation(summary = "내 채팅방 목록 조회", description = "나의 채팅방 목록을 최신순으로 조회합니다.")
    @GetMapping("/chat-rooms")
    public ResponseEntity<Page<AiChatRoomResponseDto>> getMyChatRooms(
            @ParameterObject @PageableDefault(sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(aiService.getMyChatRooms(pageable));
    }

    @Operation(summary = "연결된 채팅방 존재 여부 확인", 
               description = "공지사항/게시글/청원 상세 화면 진입 시, 해당 글과 연결된 기존 채팅방이 있는지 확인합니다.")
    @GetMapping("/chat-rooms/source")
    public ResponseEntity<AiChatRoomCheckResponseDto> checkChatRoomBySource(
            @Parameter(description = "소스 타입 (NOTICE, POST, PETITION)", required = true) 
            @RequestParam AiSourceType sourceType,
            
            @Parameter(description = "소스 ID (공지사항 ID 등)", required = true) 
            @RequestParam Long sourceId
    ) {
        return ResponseEntity.ok(aiService.checkChatRoomBySource(sourceType, sourceId));
    }

    // --- 메시지 ---

    @Operation(summary = "AI와 대화하기 (방 생성/메시지 전송 통합)", 
               description = "**[새 채팅]** `roomId`를 `null`로 보내면 새 방을 만들고 답변합니다.\n" +
                             "**[이어하기]** `roomId`를 넣어서 보내면 해당 방에서 대화를 이어갑니다.")
    @PostMapping("/chat")
    public ResponseEntity<AiAskResponseDto> chat(@RequestBody AiAskRequestDto dto) {
        return ResponseEntity.ok(aiService.chat(dto));
    }

    @Operation(summary = "채팅 내역 조회", description = "특정 채팅방의 과거 대화 내용을 조회합니다.")
    @GetMapping("/chat-rooms/{roomId}/messages")
    public ResponseEntity<Page<AiChatMessageResponseDto>> getChatMessages(
            @PathVariable Long roomId,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(aiService.getChatMessages(roomId, pageable));
    }

    // --- 유틸리티 ---
    
    @Operation(summary = "랜덤 인사말/캐릭터 조회", description = "앱 실행 시 보여줄 랜덤 인사말과 캐릭터 이미지를 반환합니다.")
    @GetMapping("/random-greeting")
    public ResponseEntity<RandomGreetingResponseDto> getRandomGreeting() {
        return ResponseEntity.ok(aiService.getRandomGreeting());
    }

    // 👇 [신규 기능들]

    @Operation(summary = "채팅방 상세 정보 조회 (헤더용)", description = "채팅방 입장 시 상단에 띄울 캐릭터 정보와 방 제목을 조회합니다.")
    @GetMapping("/chat-rooms/{roomId}")
    public ResponseEntity<AiChatRoomDetailResponseDto> getChatRoomDetail(@PathVariable Long roomId) {
        return ResponseEntity.ok(aiService.getChatRoomDetail(roomId));
    }

    @Operation(summary = "채팅방 핀 토글", description = "채팅방 고정/해제")
    @PatchMapping("/chat-rooms/{roomId}/pin")
    public ResponseEntity<Void> toggleChatRoomPin(@PathVariable Long roomId) {
        aiService.toggleChatRoomPin(roomId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "채팅방 제목 수정 (사용자 수동)", description = "사용자가 채팅방 제목을 직접 수정합니다.")
    @PatchMapping("/chat-rooms/{roomId}/title")
    public ResponseEntity<Void> updateChatRoomTitle(
            @PathVariable Long roomId,
            @RequestBody @Validated ChatRoomTitleUpdateRequestDto dto // 👈 Map 대신 DTO 사용
    ) {
        // DTO에서 title 꺼내서 서비스로 전달
        aiService.updateChatRoomTitle(roomId, dto.title());
        return ResponseEntity.ok().build();
    }
}