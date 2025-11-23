package com.campusya.controller;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.petition.PetitionCreateRequestDto;
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.petition.SignatureCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.service.PetitionService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.campusya.domain.enums.PetitionSortType; // 👈 Enum 임포트
import org.springframework.data.domain.PageRequest;

import java.io.IOException;
import java.util.List;

@Tag(name = "Petition", description = "학생 청원 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/petitions")
public class PetitionController {

    private final PetitionService petitionService;

    @Operation(summary = "청원 생성 (이미지 포함)", description = "새로운 청원을 등록합니다. 마감일은 자동으로 30일 뒤로 설정됩니다.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> createPetition(
            @RequestPart("dto") @Validated PetitionCreateRequestDto dto,
            @RequestPart(value = "images", required = false) List<MultipartFile> images
    ) throws IOException {
        petitionService.createPetition(dto, images);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "청원 목록 조회 및 검색", 
               description = "청원 목록을 조회하거나 검색합니다. 상태/카테고리 필터링이 가능합니다.")
    @GetMapping
    public ResponseEntity<Page<PetitionResponseDto>> getPetitions(
            @Parameter(description = "상태 필터 (ONGOING, EXPIRED, WAITING, ANSWERED)") 
            @RequestParam(required = false) PetitionStatus status,
            
            @Parameter(description = "카테고리 필터 (FACILITY, ACADEMIC, WELFARE, FINANCE, HUMAN_RIGHTS, ETC)") 
            @RequestParam(required = false) PetitionCategory category,
            
            @Parameter(description = "검색어 (제목+내용)") 
            @RequestParam(required = false) String query,

            // 👇 [수정] Pageable 대신 page, size, sort를 직접 명시
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "페이지 크기", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "정렬 기준 (기본값: LATEST)")
            @RequestParam(defaultValue = "LATEST") PetitionSortType sort // 👈 드롭다운 생성됨!
    ) {
        
        // 1. Enum -> Pageable 변환 로직
        Pageable pageable = PageRequest.of(page, size, sort.getSort());

        // 2. 서비스 호출 (서비스 코드는 수정할 필요 없음!)
        Page<PetitionResponseDto> result = petitionService.getPetitions(status, category, query, pageable);
        return ResponseEntity.ok(result);
    }
    
    @Operation(summary = "인기 청원 조회 (Top 3)", description = "현재 진행 중인 청원 중 동의 수가 많은 상위 3개를 반환합니다.")
    @GetMapping("/hot")
    public ResponseEntity<List<PetitionResponseDto>> getHotPetitions() {
        return ResponseEntity.ok(petitionService.getHotPetitions());
    }

    @Operation(summary = "청원 상세 조회", description = "특정 청원의 상세 정보를 조회합니다.")
    @GetMapping("/{petitionId}")
    public ResponseEntity<PetitionResponseDto> getPetitionDetail(@PathVariable Long petitionId) {
        PetitionResponseDto response = petitionService.getPetitionDetail(petitionId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "청원 동의 (서명)", description = "청원에 동의 메시지를 남기고 서명합니다. (1인 1회)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "동의 성공"),
            @ApiResponse(responseCode = "400", description = "이미 동의했거나 만료된 청원인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/{petitionId}/signatures")
    public ResponseEntity<Void> signPetition(
            @PathVariable Long petitionId,
            @RequestBody @Validated SignatureCreateRequestDto dto) {
        
        petitionService.signPetition(petitionId, dto);
        return ResponseEntity.ok().build();
    }
}