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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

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

    @Operation(summary = "[V1] AI와 대화하기 (방 생성/이어하기/답변 재생성 통합 - 동기화 방식)", 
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

    /**
     * 👇 [V2 스트리밍 신규 추가] 프론트엔드를 위한 상세 가이드 포함
     */
    @Operation(summary = "[V2] AI와 대화하기 (SSE 스트리밍 & 동적 출처 렌더링)", 
               description = """
                       **🚨 [프론트엔드 필독] 스트리밍 통신 및 출처 표기 가이드 🚨**
                       
                       이 API는 `SseEmitter`를 통해 응답을 잘게 쪼개서 실시간으로 내려줍니다.
                       Fetch API 등을 사용하여 응답 스트림을 구독해야 합니다.
                       
                       ---
                       
                       ### 1. Request Body (AiStreamRequestDto) 주요 필드
                       - `actionType` (필수): `NEW`(새 대화/이어하기), `REGENERATE`(답변 다시 줘), `EDIT`(내 과거 질문 수정). 백엔드 로깅 및 처리를 위해 명확히 구분해서 보내주세요.
                       
                       ### 2. SSE 이벤트 종류 및 처리 방법
                       
                       **이벤트 A: `event: sources` (선 전송 데이터)**
                       - AI가 텍스트를 생성하기 **직전, 단 1번** 전송됩니다.
                       - **데이터:** 이번 질문과 관련하여 AI가 검색한 '참고문헌 리스트(JSON 배열)'입니다.
                       - **프론트엔드 역할:** 화면에 바로 그리지 말고, `const hiddenSources = JSON.parse(data)` 형태로 **메모리에 조용히 보관**해 둡니다.
                       
                       **이벤트 B: `event: message` (실시간 텍스트 스트리밍)**
                       - AI의 답변이 생성되는 대로 수십 번에 걸쳐 쪼개져서(Chunk) 전송됩니다.
                       - 텍스트 중간에 `<cite>4</cite>`, `<cite>1</cite>` 같은 태그가 섞여서 옵니다.
                       
                       ---
                       
                       ### 3. 🎯 핵심: 출처 번호 동적 렌더링 (1, 2, 4 -> ①, ②, ③)
                       AI는 검색된 5개의 소스 중 3번을 안 쓰고 1, 2, 4번만 참고할 수 있습니다. 
                       유저 화면에 [1], [2], [4]로 이빨 빠진 번호가 나오지 않게 하려면 프론트엔드에서 **가로채기(Interceptor)**를 해야 합니다.
                       
                       **[프론트엔드 구현 로직 (Pseudo-code)]**
                       1. `displayCounter = 1` 변수와 `citationMap = {}` 사전을 준비합니다.
                       2. 텍스트 청크에서 `<cite>X</cite>`가 파싱될 때마다:
                          - **`citationMap[X]`가 없다면 (처음 등장한 번호):**
                            `citationMap[X] = displayCounter` 저장.
                            화면에는 `displayCounter` 값으로 **예쁜 뱃지(예: ①)**를 그립니다.
                            아까 보관해둔 `hiddenSources` 배열에서 `targetId == X`인 데이터를 찾아, **화면 하단 참고문헌 UI 리스트의 마지막에 추가**합니다.
                            `displayCounter++` (다음 뱃지는 2번).
                          - **`citationMap[X]`가 있다면 (이미 등장했던 번호):**
                            새 번호를 따지 않고, `citationMap[X]`에 저장된 번호로 다시 뱃지를 그립니다.
                            하단 리스트에는 이미 있으므로 추가하지 않습니다.
                       
                       이렇게 하면 AI가 어떤 문서를 건너뛰더라도, 유저 화면에는 항상 **①, ②, ③...** 순서대로 완벽하게 정렬된 출처가 보입니다!
                       """)
    @PostMapping(value = "/v2/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@Validated @RequestBody AiStreamRequestDto dto) {
        return aiService.streamChat(dto);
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