package com.campusya.controller;

import com.campusya.dto.term.TermResponseDto;
import com.campusya.service.TermService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Term", description = "약관 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/terms")
public class TermController {

    private final TermService termService;

    @Operation(summary = "활성화된 약관 목록 조회", description = "회원가입 시 유저에게 노출할 활성화된 약관 목록을 조회합니다.")
    @GetMapping
    public ResponseEntity<List<TermResponseDto>> getActiveTerms() {
        return ResponseEntity.ok(termService.getActiveTerms());
    }
}