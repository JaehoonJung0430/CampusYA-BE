package com.campusya.controller.v2;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionSortType;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.PetitionResponseDto;
// import com.campusya.dto.petition.SignatureResponseDto;
import com.campusya.service.PetitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "V2 Petition", description = "V2 청원 조회 API (외부인 목록 조회용)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/v2/campuses/{campusId}/petitions")
public class V2PetitionController {

    private final PetitionService petitionService;

    @Operation(summary = "청원 목록 조회 및 검색", 
               description = "캠퍼스별 청원 목록을 조회하거나 검색합니다. 상태/카테고리 필터링이 가능합니다.")
    @GetMapping
    public ResponseEntity<Page<PetitionResponseDto>> getPetitions(
            @Parameter(description = "조회할 캠퍼스 ID", example = "1") 
            @PathVariable Long campusId,
            
            @Parameter(description = "상태 필터 (ONGOING, EXPIRED, WAITING, ANSWERED)") 
            @RequestParam(required = false) PetitionStatus status,
            
            @Parameter(description = "카테고리 필터 (FACILITY, ACADEMIC, WELFARE, FINANCE, HUMAN_RIGHTS, ETC)") 
            @RequestParam(required = false) PetitionCategory category,
            
            @Parameter(description = "검색어 (제목+내용)") 
            @RequestParam(required = false) String query,
            
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "페이지 크기", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준 (기본값: LATEST)") 
            @RequestParam(defaultValue = "LATEST") PetitionSortType sort
    ) {
        Pageable pageable = PageRequest.of(page, size, sort.getSort());
        return ResponseEntity.ok(petitionService.getPetitionsV2(campusId, status, category, query, pageable));
    }

    /*
     * 🚨 [기획/보안 정책] 외부인(비로그인) 청원 상세 및 서명 내역 조회 차단
     * 학교 내부 이슈의 외부 가십화를 방지하기 위해 V2에서는 상세 내용을 제공하지 않습니다.
     * 로그인한 재학생은 기존 V1 API(/petitions/{petitionId})를 사용합니다.
     * 추후 정책 변경 시 주석을 해제하여 사용하세요.
     * @Operation(summary = "청원 상세 조회 (정책상 비활성화)", description = "특정 청원의 상세 정보를 조회합니다.")
    @GetMapping("/{petitionId}")
    public ResponseEntity<PetitionResponseDto> getPetitionDetail(
            @Parameter(description = "캠퍼스 ID") @PathVariable Long campusId,
            @Parameter(description = "청원 ID") @PathVariable Long petitionId
    ) {
        return ResponseEntity.ok(petitionService.getPetitionDetailV2(campusId, petitionId));
    }

    @Operation(summary = "청원 서명 목록 조회 (정책상 비활성화)", description = "해당 청원의 서명 목록을 조회합니다.")
    @GetMapping("/{petitionId}/signatures")
    public ResponseEntity<Page<SignatureResponseDto>> getPetitionSignatures(
            @Parameter(description = "캠퍼스 ID") @PathVariable Long campusId,
            @Parameter(description = "청원 ID") @PathVariable Long petitionId,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "20") @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(petitionService.getPetitionSignaturesV2(campusId, petitionId, pageable));
    }
    */
}