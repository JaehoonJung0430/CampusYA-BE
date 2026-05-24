package com.campusya.controller;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionSortType;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.petition.*;
import com.campusya.dto.petition.PetitionStatusUpdateRequestDto;
import com.campusya.service.PetitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Tag(name = "Petition", description = "학생 청원 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/petitions")
public class PetitionController {

    private final PetitionService petitionService;

    // 👇 [수정] 반환값 Void -> PetitionCreateResponseDto, Swagger 응답 명세 추가
    @Operation(summary = "청원 생성 (이미지 포함)", description = "새로운 청원을 등록합니다. 마감일은 캠퍼스 정책에 따라 자동으로 설정됩니다.\n🚨 주의: dto 내부의 agreedTermIds에는 반드시 'PETITION_CREATE(청원 작성)' 카테고리의 필수 약관 ID가 포함되어야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "청원 생성 성공 (생성된 ID 반환)", 
                         content = @Content(schema = @Schema(implementation = PetitionCreateResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "잘못된 요청 (필수 약관 누락 등)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "413", description = "파일 용량 초과 (10MB 제한)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PetitionCreateResponseDto> createPetition(
            @RequestPart("dto") @Validated PetitionCreateRequestDto dto,
            @RequestPart(value = "images", required = false) List<MultipartFile> images
    ) throws IOException {
        Long petitionId = petitionService.createPetition(dto, images);
        return ResponseEntity.ok(new PetitionCreateResponseDto(petitionId));
    }

    @Operation(summary = "청원 목록 조회 및 검색", description = "청원 목록을 조회하거나 검색합니다. 상태/카테고리 필터링이 가능합니다.")
    @GetMapping
    public ResponseEntity<Page<PetitionResponseDto>> getPetitions(
            @Parameter(description = "상태 필터 (ONGOING, EXPIRED, WAITING, ANSWERED)") @RequestParam(required = false) PetitionStatus status,
            @Parameter(description = "카테고리 필터 (FACILITY, ACADEMIC, WELFARE, FINANCE, HUMAN_RIGHTS, ETC)") @RequestParam(required = false) PetitionCategory category,
            @Parameter(description = "검색어 (제목+내용)") @RequestParam(required = false) String query,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준 (기본값: LATEST)") @RequestParam(defaultValue = "LATEST") PetitionSortType sort
    ) {
        Pageable pageable = PageRequest.of(page, size, sort.getSort());
        Page<PetitionResponseDto> result = petitionService.getPetitions(status, category, query, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "청원 상세 조회", description = "특정 청원의 상세 정보를 조회합니다.")
    @GetMapping("/{petitionId}")
    public ResponseEntity<PetitionResponseDto> getPetitionDetail(@PathVariable Long petitionId) {
        return ResponseEntity.ok(petitionService.getPetitionDetail(petitionId));
    }

    @Operation(summary = "청원 동의 (서명)", 
               description = "청원에 동의 메시지를 남기고 서명합니다. (1인 1회)\n" +
                             "- **공개 여부(`isPublic`)**: `true`면 목록에 메시지 노출, `false`면 비공개 처리(카운트만 반영)됩니다.\n" +
                             "🚨 **주의**: Request Body의 agreedTermIds에는 반드시 'PETITION_SIGN(청원 동의)' 카테고리의 필수 약관 ID가 포함되어야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "동의 성공"),
            @ApiResponse(responseCode = "400", description = "이미 동의했거나 만료된 청원, 또는 필수 약관 누락인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/{petitionId}/signatures")
    public ResponseEntity<Void> signPetition(
            @PathVariable Long petitionId,
            @RequestBody @Validated SignatureCreateRequestDto dto) {
        petitionService.signPetition(petitionId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "청원 서명 목록 조회 (페이징)", 
               description = "해당 청원에 등록된 **모든 서명**을 최신순으로 조회합니다.\n" +
                             "- 닉네임은 반환되지 않습니다 (익명 보장).\n" +
                             "- **비공개 서명**도 목록에 포함되나, 메시지는 **'비공개 의견입니다.'**로 마스킹 처리되어 시간과 함께 표시됩니다.")
    @GetMapping("/{petitionId}/signatures")
    public ResponseEntity<Page<SignatureResponseDto>> getPetitionSignatures(
            @Parameter(description = "청원 ID") @PathVariable Long petitionId,
            @Parameter(description = "페이지 번호 (0부터 시작)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기", example = "20") @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SignatureResponseDto> result = petitionService.getPetitionSignatures(petitionId, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "[관리자/학생회] 청원 공식 답변 등록", 
               description = "청원에 공식 답변을 등록하고 상태를 '답변 완료(ANSWERED)'로 변경합니다.<br>" +
                             "🚨 **주의:** 서명이 진행 중(`ONGOING`)인 청원에는 답변할 수 없으며, 마감되어 `WAITING` 또는 `EXPIRED` 상태인 청원에만 등록 가능합니다.")
    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT_COUNCIL')")
    @PostMapping("/{petitionId}/answer")
    public ResponseEntity<Void> answerPetition(
            @PathVariable Long petitionId,
            @RequestBody @Validated PetitionAnswerRequestDto dto) {
        petitionService.answerPetition(petitionId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "[관리자/학생회] 청원 공식 답변 수정", 
               description = "이미 등록된 답변을 수정합니다. (작성자와 무관하게 학생회/관리자 권한이면 가능)<br>" +
                             "🚨 **주의:** 이미 답변이 완료된(`ANSWERED`) 상태의 청원에만 호출할 수 있습니다.")
    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT_COUNCIL')")
    @PatchMapping("/{petitionId}/answer")
    public ResponseEntity<Void> updatePetitionAnswer(
            @PathVariable Long petitionId,
            @RequestBody @Validated PetitionAnswerRequestDto dto) {
        petitionService.updatePetitionAnswer(petitionId, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "[관리자] 청원 상태 변경", 
               description = "관리자 전용으로 청원 상태를 변경합니다. Swagger에서 상태를 선택하여 즉시 변경할 수 있습니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "청원 상태 변경 성공"),
            @ApiResponse(responseCode = "403", description = "권한 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "404", description = "청원을 찾을 수 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
        @PreAuthorize("hasRole('ADMIN')")
        @PatchMapping("/{petitionId}/status")
        public ResponseEntity<Void> updatePetitionStatus(
            @PathVariable Long petitionId,
            @Parameter(description = "변경할 상태 (드롭다운에서 선택)", required = true,
                schema = @Schema(type = "string", allowableValues = {"ONGOING", "EXPIRED", "WAITING", "ANSWERED"}))
            @RequestParam PetitionStatus status) {
        petitionService.updatePetitionStatus(petitionId, new PetitionStatusUpdateRequestDto(status));
        return ResponseEntity.ok().build();
        }

    // 데이터 리포트 추출 API
    @Operation(summary = "[관리자/학생회] 청원 데이터 리포트 추출 (비동기)", 
               description = "청원 데이터(엑셀, PDF, 원본 학생증)를 추출하여 요청자의 이메일로 압축 발송합니다. 응답은 즉시 202 Accepted를 반환합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "202", description = "추출 작업이 성공적으로 큐에 등록되었으며, 완료 시 이메일로 발송됩니다."),
            @ApiResponse(responseCode = "403", description = "권한 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "404", description = "청원을 찾을 수 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT_COUNCIL')")
    @PostMapping("/{petitionId}/export")
    public ResponseEntity<Void> exportPetition(@PathVariable Long petitionId) {
        petitionService.exportPetition(petitionId);
        // 작업이 비동기로 백그라운드에서 진행되므로 202 Accepted 반환
        return ResponseEntity.accepted().build(); 
    }

    @Operation(summary = "[관리자] 과거 청원 추출(Export) 내역 비밀번호 및 링크 재발급", 
               description = "기존에 추출했던 특정 리포트(Export ID)의 암호화된 비밀번호를 평문으로 복호화하고, 24시간 유효한 새로운 다운로드 링크를 발급합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "재발급 성공", content = @Content(schema = @Schema(implementation = ExportReissueResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "권한 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "404", description = "해당 추출 내역을 찾을 수 없음", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/exports/{exportId}/reissue")
    public ResponseEntity<ExportReissueResponseDto> reissueExportData(@PathVariable Long exportId) {
        return ResponseEntity.ok(petitionService.reissueExportData(exportId));
    }
}