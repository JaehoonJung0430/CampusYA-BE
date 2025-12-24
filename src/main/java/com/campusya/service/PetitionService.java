package com.campusya.service;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.PetitionAnswerRequestDto;
import com.campusya.dto.petition.PetitionCreateRequestDto;
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.petition.SignatureCreateRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface PetitionService {
    
    // 청원 생성 (이미지 포함)
    void createPetition(PetitionCreateRequestDto dto, List<MultipartFile> images) throws IOException;

    // 청원 목록 조회 (검색 포함)
    Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable);

    // 청원 상세 조회
    PetitionResponseDto getPetitionDetail(Long petitionId);

    // 청원 동의
    void signPetition(Long petitionId, SignatureCreateRequestDto dto);

    // 공식 답변 등록 (학생회/관리자)
    void answerPetition(Long petitionId, PetitionAnswerRequestDto dto);

    // 공식 답변 수정 (학생회/관리자)
    void updatePetitionAnswer(Long petitionId, PetitionAnswerRequestDto dto);
}