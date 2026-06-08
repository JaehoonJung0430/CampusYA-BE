package com.campusya.service;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.*;
import com.campusya.dto.petition.PetitionStatusUpdateRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface PetitionService {
    
    // 👇 [수정] 반환 타입을 void -> Long으로 변경 (생성된 ID 반환)
    Long createPetition(PetitionCreateRequestDto dto, List<MultipartFile> images) throws IOException;

    Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable);

    PetitionResponseDto getPetitionDetail(Long petitionId);

    void signPetition(Long petitionId, SignatureCreateRequestDto dto);

    Page<SignatureResponseDto> getPetitionSignatures(Long petitionId, Pageable pageable);

    void answerPetition(Long petitionId, PetitionAnswerRequestDto dto);

    void updatePetitionAnswer(Long petitionId, PetitionAnswerRequestDto dto);

    void updatePetitionStatus(Long petitionId, PetitionStatusUpdateRequestDto dto);

    void exportPetition(Long petitionId);

    // 특정 추출 내역 재발급 (비밀번호 확인 및 새 링크 발급)
    com.campusya.dto.petition.ExportReissueResponseDto reissueExportData(Long exportId);

    // [V2] 청원 목록 조회 (외부인 공개)
    Page<PetitionResponseDto> getPetitionsV2(Long campusId, PetitionStatus status, PetitionCategory category, String query, Pageable pageable);
}