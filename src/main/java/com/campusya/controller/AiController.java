package com.campusya.controller;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.*;
import com.campusya.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "AI", description = "AI 채팅(v2) API - 대화 브랜칭 및 Gemini 스타일 경로 조회 지원")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    // --- 채팅방 관리 ---

    @Operation(summary = "내 채팅방 목록 조회", description = "나의 채팅방 목록을 최신 업데이트 순으로 조회합니다.")
    @GetMapping("/chat-rooms")
    public ResponseEntity<Page<AiChatRoomResponseDto>> getMyChatRooms(
            @ParameterObject @PageableDefault(sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(aiService.getMyChatRooms(pageable));
    }

    @Operation(summary = "연결된 채팅방 존재 여부 확인", 
               description = "공지/게시글/청원 상세 화면 진입 시, 해당 글과 연결된 기존 채팅방이 있는지 확인합니다.")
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

    @Operation(summary = "AI와 대화하기 (방 생성/이어하기/답변 재생성 통합)", 
               description = """
                       유저의 질문을 전송하고 AI의 답변을 받습니다. (대화 트리 Branching 지원)
                       
                       **[프론트엔드 파라미터 전송 가이드]**
                       **1. 새 채팅 시작:** `roomId` = null, `parentMessageId` = null
                       
                       **2. 일반적인 대화 이어하기:** `roomId` = 현재 방 ID, `parentMessageId` = 화면에 보이는 가장 마지막 AI 답변의 `messageId`
                       *(만약 parentMessageId를 null로 보내면, 서버가 알아서 현재 방의 가장 최신 메시지를 부모로 삼습니다.)*
                       
                       **3. [핵심] 답변 재생성 / 과거 질문 수정하기:**
                       - 만약 유저가 과거의 특정 지점으로 돌아가서 "다른 질문"을 하거나 "재생성"을 누른다면?
                       - `parentMessageId` = **돌아가고자 하는 분기점 바로 직전 메시지의 ID**
                       - 요청을 보내는 순간, 기존 대화 줄기(Branch)는 버려지고 **새로운 대화 줄기가 뻗어나가며 "최신 활성 경로(Active Path)"로 등록**됩니다.
                       """)
    @PostMapping("/chat")
    public ResponseEntity<AiAskResponseDto> chat(@RequestBody AiAskRequestDto dto) {
        return ResponseEntity.ok(aiService.chat(dto));
    }

    @Operation(summary = "채팅 내역 조회 (Gemini 스타일 활성 경로 렌더링)", 
               description = """
                       **[매우 중요]** 이 API는 채팅방의 '모든' 메시지를 반환하지 않습니다.
                       제미나이(Gemini)처럼, **가장 최근에 대화가 이뤄진 단 하나의 활성 대화 줄기(Active Path)만 반환**합니다.
                       
                       - 유저가 과거 대화에서 분기(Branch)를 쳐서 딴소리를 했다면, 기존에 버려진 가지의 대화 내역은 응답에서 **자동으로 숨김(Hide) 처리**됩니다.
                       - 프론트엔드는 이 API가 주는 응답 배열(List)을 별도의 가공 없이 **그대로 화면에 시간순으로 순서대로 렌더링**하기만 하면 됩니다. (UI 복잡도 Zero)
                       
                       **페이징 주의:** 트리 구조의 특성상 내부적으로 리스트 전체를 뽑아낸 후 메모리 페이징을 적용하므로, 일반적인 채팅 분량에서 사용을 권장합니다.
                       """)
    @GetMapping("/chat-rooms/{roomId}/messages")
    public ResponseEntity<Page<AiChatMessageResponseDto>> getChatMessages(
            @PathVariable Long roomId,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(aiService.getChatMessages(roomId, pageable));
    }

    // --- 유틸리티 및 기타 ---
    
    @Operation(summary = "랜덤 인사말/캐릭터 조회")
    @GetMapping("/random-greeting")
    public ResponseEntity<RandomGreetingResponseDto> getRandomGreeting() {
        return ResponseEntity.ok(aiService.getRandomGreeting());
    }

    @Operation(summary = "채팅방 상세 정보 조회 (헤더용)")
    @GetMapping("/chat-rooms/{roomId}")
    public ResponseEntity<AiChatRoomDetailResponseDto> getChatRoomDetail(@PathVariable Long roomId) {
        return ResponseEntity.ok(aiService.getChatRoomDetail(roomId));
    }

    @Operation(summary = "채팅방 핀 토글")
    @PatchMapping("/chat-rooms/{roomId}/pin")
    public ResponseEntity<Void> toggleChatRoomPin(@PathVariable Long roomId) {
        aiService.toggleChatRoomPin(roomId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "채팅방 제목 수정")
    @PatchMapping("/chat-rooms/{roomId}/title")
    public ResponseEntity<Void> updateChatRoomTitle(
            @PathVariable Long roomId,
            @RequestBody @Validated ChatRoomTitleUpdateRequestDto dto 
    ) {
        aiService.updateChatRoomTitle(roomId, dto.title());
        return ResponseEntity.ok().build();
    }
}