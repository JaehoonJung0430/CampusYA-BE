// src/main/java/com/campusya/controller/AiController.java
package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import com.campusya.dto.ai.RandomGreetingResponseDto; // 👈 [신규]
import com.campusya.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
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

@Tag(name = "AI", description = "AI 챗봇 기능 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    @Operation(summary = "AI에게 질문하기", description = "AI 챗봇에게 질문을 보냅니다. searchInternalData=true일 경우 RAG(내부 DB) 검색을, false일 경우 일반 대화를 수행합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "AI 답변 생성 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 요청 (AI_CLIENT_ERROR 등)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "429", description = "일일 토큰 사용량 초과 (TOKEN_LIMIT_EXCEEDED)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "503", description = "AI 서버 과부하 (AI_SERVER_ERROR)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/ask")
    public ResponseEntity<AiAskResponseDto> askAi(@RequestBody @Validated AiAskRequestDto dto) {
        AiAskResponseDto response = aiService.askAi(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "AI 대화 이력 조회", description = "현재 로그인한 사용자의 AI 대화 이력을 최신순으로, 페이지네이션하여 조회합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/history")
    public ResponseEntity<Page<AiHistoryResponseDto>> getAiHistory(@ParameterObject Pageable pageable) {
        Page<AiHistoryResponseDto> history = aiService.getAiHistory(pageable);
        return ResponseEntity.ok(history);
    }

    /**
     * [신규] 랜덤 AI 인사말 및 홈 캐릭터 이미지 조회
     */
    @Operation(summary = "랜덤 인사말/캐릭터 조회 (가벼운 API)",
               description = "앱 재실행(Resume) 등 UI 갱신이 필요할 때 호출합니다. " +
                             "현재 로그인한 유저의 캠퍼스에 맞는 '랜덤' 인사말과 '랜덤' 홈 캐릭터 이미지를 반환합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/random-greeting")
    public ResponseEntity<RandomGreetingResponseDto> getRandomGreeting() {
        RandomGreetingResponseDto response = aiService.getRandomGreeting();
        return ResponseEntity.ok(response);
    }
}