package com.campusya.controller;

import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import com.campusya.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController
@RequiredArgsConstructor
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    @PostMapping("/ask")
    public ResponseEntity<AiAskResponseDto> askAi(@RequestBody @Validated AiAskRequestDto dto) {
        AiAskResponseDto response = aiService.askAi(dto);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/history")
    public ResponseEntity<Page<AiHistoryResponseDto>> getAiHistory(@ParameterObject Pageable pageable) {
        Page<AiHistoryResponseDto> history = aiService.getAiHistory(pageable);
        return ResponseEntity.ok(history);
    }
}