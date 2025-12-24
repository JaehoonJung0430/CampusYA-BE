package com.campusya.service;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface PetitionService {
    
    void createPetition(PetitionCreateRequestDto dto, List<MultipartFile> images) throws IOException;

    Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable);

    PetitionResponseDto getPetitionDetail(Long petitionId);

    // 👇 [수정] 서명 등록 (isPublic 포함된 DTO 사용)
    void signPetition(Long petitionId, SignatureCreateRequestDto dto);

    // 👇 [추가] 서명 목록 조회 (페이징)
    Page<SignatureResponseDto> getPetitionSignatures(Long petitionId, Pageable pageable);

    void answerPetition(Long petitionId, PetitionAnswerRequestDto dto);

    void updatePetitionAnswer(Long petitionId, PetitionAnswerRequestDto dto);
}