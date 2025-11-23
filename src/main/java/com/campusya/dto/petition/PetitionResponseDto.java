// src/main/java/com/campusya/dto/petition/PetitionResponseDto.java
package com.campusya.dto.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.PetitionImage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Builder
public record PetitionResponseDto(
        @Schema(description = "청원 ID") Long petitionId,
        @Schema(description = "청원 제목") String title,
        
        @Schema(description = "청원 내용 (상세 조회 시에만 포함)") 
        String content,
        
        @Schema(description = "내용 미리보기 (목록 조회 시에만 포함, 100자 제한)") // 👈 [추가]
        String preview,
        
        @Schema(description = "카테고리") PetitionCategory category,
        @Schema(description = "상태") PetitionStatus status,
        @Schema(description = "현재 동의 수") int signatureCount,
        @Schema(description = "목표 동의 수") int signatureGoal,
        @Schema(description = "달성률 (%)") double percentage,
        
        @Schema(description = "작성자 (항상 '익명' 반환)") 
        String authorNickname,
        
        @Schema(description = "시작일") LocalDateTime startDate,
        @Schema(description = "마감일") LocalDateTime endDate,
        @Schema(description = "남은 일수") long daysLeft,
        @Schema(description = "답변 내용") String answerContent,
        @Schema(description = "내가 동의했는지 여부") boolean isAgreed,
        @Schema(description = "내 동의 메시지") String mySignatureMessage,
        
        @Schema(description = "이미지 URL 목록 (상세 조회 시에만 포함)") 
        List<String> imageUrls,
        
        @Schema(description = "대표(썸네일) 이미지 URL") 
        String thumbnailUrl
) {
    // [공통 로직] 기본 정보 계산
    private static PetitionResponseDtoBuilder baseBuilder(Petition petition, boolean isAgreed, String mySignatureMessage) {
        long daysLeft = ChronoUnit.DAYS.between(LocalDateTime.now(), petition.getEndDate());
        double percentage = (double) petition.getSignatureCount() / petition.getSignatureGoal() * 100.0;

        // 대표 이미지 추출
        String thumbnailUrl = null;
        if (!petition.getImages().isEmpty()) {
            // imageOrder 기준 정렬 후 첫 번째
            thumbnailUrl = petition.getImages().stream()
                    .min(Comparator.comparing(PetitionImage::getImageOrder))
                    .map(PetitionImage::getImageUrl)
                    .orElse(null);
        }

        return PetitionResponseDto.builder()
                .petitionId(petition.getId())
                .title(petition.getTitle())
                .category(petition.getCategory())
                .status(petition.getStatus())
                .signatureCount(petition.getSignatureCount())
                .signatureGoal(petition.getSignatureGoal())
                .percentage(Math.min(percentage, 100.0))
                .authorNickname("익명") // 👈 [수정] 항상 익명 처리
                .startDate(petition.getStartDate())
                .endDate(petition.getEndDate())
                .daysLeft(daysLeft)
                .answerContent(petition.getAnswerContent())
                .isAgreed(isAgreed)
                .mySignatureMessage(mySignatureMessage)
                .thumbnailUrl(thumbnailUrl);
    }

    // 1. [목록용] 가벼운 DTO (Content, ImageList 제외, Preview 추가)
    public static PetitionResponseDto fromForList(Petition petition) {
        // 미리보기 생성 (공백 제거 후 100자)
        String cleanedContent = petition.getContent().replaceAll("\\s+", " ").trim();
        String preview = cleanedContent.length() > 100 ? cleanedContent.substring(0, 100) + "..." : cleanedContent;

        return baseBuilder(petition, false, null) // 목록에선 isAgreed false 처리 (성능 최적화)
                .content(null) // 👈 데이터 절약
                .imageUrls(null) // 👈 데이터 절약
                .preview(preview)
                .build();
    }

    // 2. [상세용] 무거운 DTO (전체 데이터 포함)
    public static PetitionResponseDto fromForDetail(Petition petition, boolean isAgreed, String mySignatureMessage) {
        // 전체 이미지 리스트
        List<String> imageUrls = petition.getImages().stream()
                .sorted(Comparator.comparing(PetitionImage::getImageOrder))
                .map(PetitionImage::getImageUrl)
                .collect(Collectors.toList());

        return baseBuilder(petition, isAgreed, mySignatureMessage)
                .content(petition.getContent()) // 전체 본문
                .imageUrls(imageUrls) // 전체 이미지
                .preview(null)
                .build();
    }
}