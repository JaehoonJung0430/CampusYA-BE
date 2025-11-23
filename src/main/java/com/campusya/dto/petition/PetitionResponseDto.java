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
        @Schema(description = "청원 내용") String content,
        @Schema(description = "카테고리") PetitionCategory category,
        @Schema(description = "상태") PetitionStatus status,
        @Schema(description = "현재 동의 수") int signatureCount,
        @Schema(description = "목표 동의 수") int signatureGoal,
        @Schema(description = "달성률 (%)") double percentage,
        @Schema(description = "작성자 닉네임") String authorNickname,
        @Schema(description = "시작일") LocalDateTime startDate,
        @Schema(description = "마감일") LocalDateTime endDate,
        @Schema(description = "남은 일수") long daysLeft,
        @Schema(description = "답변 내용") String answerContent,
        @Schema(description = "내가 동의했는지 여부") boolean isAgreed,
        @Schema(description = "내 동의 메시지") String mySignatureMessage,
        @Schema(description = "이미지 URL 목록") List<String> imageUrls,      // 👈 추가
        @Schema(description = "대표(썸네일) 이미지 URL") String thumbnailUrl // 👈 추가 (목록용)
) {
    public static PetitionResponseDto from(Petition petition, boolean isAgreed, String mySignatureMessage) {
        long daysLeft = ChronoUnit.DAYS.between(LocalDateTime.now(), petition.getEndDate());
        double percentage = (double) petition.getSignatureCount() / petition.getSignatureGoal() * 100.0;

        // 이미지 처리
        List<String> imageUrls = petition.getImages().stream()
                .sorted(Comparator.comparing(PetitionImage::getImageOrder))
                .map(PetitionImage::getImageUrl)
                .collect(Collectors.toList());
        
        String thumbnailUrl = imageUrls.isEmpty() ? null : imageUrls.get(0);

        return PetitionResponseDto.builder()
                .petitionId(petition.getId())
                .title(petition.getTitle())
                .content(petition.getContent())
                .category(petition.getCategory())
                .status(petition.getStatus())
                .signatureCount(petition.getSignatureCount())
                .signatureGoal(petition.getSignatureGoal())
                .percentage(Math.min(percentage, 100.0))
                .authorNickname(petition.getUser().getNickname())
                .startDate(petition.getStartDate())
                .endDate(petition.getEndDate())
                .daysLeft(daysLeft)
                .answerContent(petition.getAnswerContent())
                .isAgreed(isAgreed)
                .mySignatureMessage(mySignatureMessage)
                .imageUrls(imageUrls)
                .thumbnailUrl(thumbnailUrl)
                .build();
    }
}