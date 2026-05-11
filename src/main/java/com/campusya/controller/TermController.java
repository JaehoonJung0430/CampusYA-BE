package com.campusya.controller;

import com.campusya.dto.term.TermResponseDto;
import com.campusya.service.TermService;
import com.campusya.domain.enums.TermCategory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Term", description = "약관 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/terms")
public class TermController {

    private final TermService termService;

    @Operation(summary = "활성화된 약관 목록 조회 (카테고리별)", description = "특정 목적(회원가입, 청원 작성 등)에 해당하는 활성화된 약관 목록을 조회합니다.\n- category 파라미터: SIGN_UP, COMMUNITY, PETITION_CREATE, PETITION_SIGN")
    @GetMapping
    public ResponseEntity<List<TermResponseDto>> getActiveTerms(
            @Parameter(description = "조회할 약관 카테고리", required = true, example = "SIGN_UP") 
            @RequestParam TermCategory category) {
        return ResponseEntity.ok(termService.getActiveTerms(category));
    }
}