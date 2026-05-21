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
import java.util.List;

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

    // @Operation(summary = "[V1] AI와 대화하기 (방 생성/이어하기/답변 재생성 통합 - 동기화 방식)",  # 삭제
    //            description = "V1 Chat API는 더 이상 지원하지 않습니다. V2 스트리밍(streamChat)을 이용하세요.")
    // @PostMapping("/chat")
    // public ResponseEntity<AiAskResponseDto> chat(@RequestBody AiAskRequestDto dto) {
    //     return ResponseEntity.ok(aiService.chat(dto));
    // }

    @Operation(summary = "[V2] AI와 대화하기 (SSE 스트리밍 & 동적 출처 렌더링)", 
               description = """
                       **🚨 [프론트엔드 필독] 스트리밍 통신 및 출처 표기 가이드 🚨**
                       
                       이 API는 `SseEmitter`를 통해 응답을 잘게 쪼개서 실시간으로 내려줍니다.
                       Fetch API 등을 사용하여 응답 스트림을 구독해야 합니다.
                       
                       ---
                       
                       ### 1. Request Body (AiStreamRequestDto) 주요 필드
                       - `actionType` (필수): `NEW`(새 대화/이어하기), `REGENERATE`(답변 다시 줘), `EDIT`(내 과거 질문 수정). 백엔드 로깅 및 처리를 위해 명확히 구분해서 보내주세요.
                       
                       ### 2. SSE 이벤트 종류 및 처리 방법
                       
                       **이벤트 A: `event: progress` (진행 상태 - 프론트엔드 UI용)**
                       - AI가 답변을 생성하기 전, 라우팅 및 검색 과정 중에 중간 상태를 전송합니다.
                       - **데이터 포맷 (JSON):**
                         1) `{"step": "SEARCHING", "keywords": ["교환학생", "신청 기한"]}`
                         2) `{"step": "FILTERING", "candidateCount": 11}`
                       - **프론트엔드 역할:** 이 이벤트를 받으면 "Searching for [키워드]..." 또는 "Filtering [N] candidates..." 같은 진행 상태(Progress) UI 텍스트나 애니메이션을 렌더링합니다. 영어 조합은 프론트엔드에서 담당합니다.
                       
                       **이벤트 B: `event: sources` (최종 참고문헌 데이터)**
                       - 필터링이 완료되고 AI가 텍스트를 생성하기 **직전, 단 1번** 전송됩니다.
                       - **데이터:** 이번 질문과 관련하여 AI가 검색한 '참고문헌 리스트(JSON 배열)'입니다.
                       - **프론트엔드 역할:** 화면에 바로 그리지 말고, `const hiddenSources = JSON.parse(data)` 형태로 **메모리에 조용히 보관**해 둡니다.
                       
                       **이벤트 C: `event: message` (실시간 텍스트 스트리밍)**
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
    public SseEmitter streamChat(@Validated @RequestBody AiStreamRequestDto dto, 
                                 jakarta.servlet.http.HttpServletResponse response) {
        
        // 2. Nginx 버퍼링 비활성화 헤더 추가 (가장 중요!)
        response.setHeader("X-Accel-Buffering", "no");
        return aiService.streamChat(dto);
    }

    @Operation(summary = "채팅 내역 조회 (Gemini 스타일 활성 경로 렌더링)", 
               description = """
                       **[매우 중요]** 이 API는 채팅방의 '모든' 메시지를 반환하지 않습니다.
                       제미나이(Gemini)처럼, **가장 최근에 대화가 이뤄진 단 하나의 활성 대화 줄기(Active Path)만 반환**합니다.
                       
                       - 유저가 과거 대화에서 분기(Branch)를 쳐서 딴소리를 했다면, 기존에 버려진 가지의 대화 내역은 응답에서 **자동으로 숨김(Hide) 처리**됩니다.
                       - 프론트엔드는 이 API가 주는 응답 배열(List)을 별도의 가공 없이 **그대로 화면에 시간순으로 순서대로 렌더링**하기만 하면 됩니다. (UI 복잡도 Zero)
                       """)
    @GetMapping("/chat-rooms/{roomId}/messages")
    public ResponseEntity<Page<AiChatMessageResponseDto>> getChatMessages(
            @PathVariable Long roomId,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(aiService.getChatMessages(roomId, pageable));
    }

    // --- 신규: AI 평가 및 분석 (Analytics Layer) ---

    @Operation(summary = "AI 답변 평가 (마이크로 피드백)",
               description = """
                       AI의 답변 메시지(messageId)에 대해 사용자가 남긴 평가(좋아요/싫어요)를 저장합니다.
                       
                       **🚨 [프론트엔드 구현 가이드 - 필독] 🚨**
                       프론트엔드는 이 API 하나로 '생성'과 '수정(덮어쓰기)'을 모두 처리합니다. (UPSERT 방식)
                       
                       ---
                       
                       ### 1. `isLiked` (필수)
                       - `true`: 좋아요 (👍)
                       - `false`: 싫어요 (👎)
                       
                       ### 2. `reasonCode` (선택, isLiked가 false일 때만 권장)
                       사용자가 싫어요를 눌렀을 때 선택할 수 있는 사유입니다. 아래 **정확한 영문 Enum 값**을 전송해주세요.
                       (사유 창을 무시하고 그냥 싫어요만 누른 경우 `null`로 전송하면 됩니다.)
                       
                       * `HALLUCINATION` : 사실과 다르거나 없는 정보예요
                       * `OUTDATED_INFO` : 너무 예전 정보예요
                       * `INTENT_MISMATCH` : 질문한 내용과 엉뚱한 대답이에요
                       * `POOR_QUALITY` : 정보가 부실하거나 도움이 안 돼요
                       * `CONTEXT_IGNORED` : 보고 있는 화면의 내용을 모르는 것 같아요
                       * `PERSONA_BREAK` : 평소 말투나 성격과 달라요
                       * `HIGH_LATENCY` : 답변이 나오는 데 너무 오래 걸렸어요
                       * `FORMATTING_ERROR` : 글씨나 표가 깨져서 읽기 불편해요
                       * `OTHERS` : 기타 (직접 입력)
                       
                       ### 3. `comment` (선택)
                       - 사용자가 직접 입력한 주관식 피드백 문자열입니다. 없으면 `null`.
                       
                       ### 4. `userContext` (선택, 연구 목적의 핵심 데이터)
                       **[매우 중요]** 사용자가 이 챗봇을 열고 질문할 당시, **앱에서 보고 있던 화면의 문맥 정보**를 객체로 전송합니다.
                       
                       * `currentScreen` (String, 필수): 현재 화면 이름 (예: `"NOTICE_DETAIL"`, `"POST_DETAIL"`, `"HOME"`, `"MY_PAGE"`)
                       * `sourceType` (String, 선택): 특정 글 안에서 열었을 경우 도메인 타입 (예: `"NOTICE"`, `"POST"`, `"PETITION"`). 일반 화면이면 `null`.
                       * `sourceId` (Long, 선택): 특정 글 안에서 열었을 경우 해당 글의 고유 ID (예: `123`). 일반 화면이면 `null`.
                       
                       **(예시) 공지사항 123번을 보다가 질문한 경우 Body:**
                       ```json
                       {
                         "isLiked": false,
                         "reasonCode": "HALLUCINATION",
                         "comment": "123번 공지사항 내용이랑 다르게 말해요.",
                         "userContext": {
                           "currentScreen": "NOTICE_DETAIL",
                           "sourceType": "NOTICE",
                           "sourceId": 123
                         }
                       }
                       ```
                       """)
    @PostMapping("/messages/{messageId}/evaluations")
    public ResponseEntity<Void> evaluateMessage(
            @Parameter(description = "평가 대상이 되는 AI 메시지의 ID", required = true)
            @PathVariable Long messageId,
            @Validated @RequestBody AiEvaluationRequestDto dto
    ) {
        aiService.evaluateMessage(messageId, dto);
        return ResponseEntity.ok().build(); 
    }

    @Operation(summary = "AI 답변 평가 취소",
               description = """
                       유저가 👎 또는 👍 버튼을 다시 눌러서 평가를 아예 취소(토글 Off)할 때 호출합니다.
                       해당 평가 내역이 DB에서 완전히 삭제됩니다.
                       """)
    @DeleteMapping("/messages/{messageId}/evaluations")
    public ResponseEntity<Void> cancelEvaluation(@PathVariable Long messageId) {
        aiService.cancelEvaluation(messageId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "AI 인터랙션 로깅 (출처 클릭 등)",
               description = """
                       사용자가 AI 채팅 화면에서 수행한 특정 행동(출처 링크 클릭, 더보기 펼침, 텍스트 복사 등)을 연구 목적으로 비동기 로깅합니다.
                       
                       **🚨 [프론트엔드 구현 가이드 - 필독] 🚨**
                       이 API는 사용자 경험에 지장을 주지 않도록 **비동기(Fire and Forget)**로 호출해주세요. (응답을 기다리지 않음)
                       
                       ---
                       
                       ### 1. `actionType` (필수)
                       아래 정의된 3가지 Enum 값 중 하나를 정확히 전송해주세요.
                       
                       * `SOURCE_CLICK` : 출처 뱃지나 링크를 완전히 클릭해서 해당 글로 이동함
                       * `SOURCE_EXPAND` : 출처 내용을 채팅창 하단 아코디언(더보기)으로 펼쳐서 확인만 함
                       * `COPY_TEXT` : AI의 답변 텍스트를 클립보드에 복사함
                       
                       ### 2. `actionMetadata` (필수)
                       발생한 행동에 대한 상세 데이터를 JSON Object 형태로 자유롭게 담아주세요.
                       
                       **[필수 규칙]** `SOURCE_CLICK` 액션일 경우, **어떤 출처를 눌렀는지** 식별하기 위해 반드시 아래 두 키를 포함해야 합니다.
                       * `sourceType`: `"NOTICE"`, `"POST"`, `"PETITION"` 중 하나
                       * `sourceId`: 해당 출처 글의 고유 번호 (Long)
                       
                       **(예시) 1번 뱃지(공지사항 45번)를 클릭했을 경우 Body:**
                       ```json
                       {
                         "actionType": "SOURCE_CLICK",
                         "actionMetadata": {
                           "sourceType": "NOTICE",
                           "sourceId": 45
                         }
                       }
                       ```
                       """)
    @PostMapping("/messages/{messageId}/interactions")
    public ResponseEntity<Void> logInteraction(
            @PathVariable Long messageId,
            @Validated @RequestBody AiInteractionLogRequestDto dto
    ) {
        aiService.logInteraction(messageId, dto);
        return ResponseEntity.ok().build();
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

    @Operation(summary = "캠퍼스별 AI 추천 질문 TOP 3 조회", description = "현재 로그인한 유저의 캠퍼스를 기준으로 관리자가 세팅한 추천 질문 3개를 조회합니다.")
    @GetMapping("/top-questions")
    public ResponseEntity<List<AiTopQuestionResponseDto>> getTopQuestions() {
        return ResponseEntity.ok(aiService.getTopQuestions());
    }
}