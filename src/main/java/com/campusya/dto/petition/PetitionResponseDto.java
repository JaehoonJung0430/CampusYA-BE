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
        
        @Schema(description = "내용 미리보기 (목록 조회 시에만 포함, 100자 제한)") 
        String preview,
        
        @Schema(description = "카테고리") PetitionCategory category,
        @Schema(description = "상태") PetitionStatus status,
        @Schema(description = "현재 동의 수") int signatureCount,
        @Schema(description = "목표 동의 수") int signatureGoal,
        @Schema(description = "달성률 (%)") double percentage,
        
        @Schema(description = "작성자 (항상 '익명' 반환)") 
        String authorNickname,
        
        @Schema(description = "청원 생성일 (작성일)")
        LocalDateTime createdAt,

        @Schema(description = "시작일") LocalDateTime startDate,
        @Schema(description = "마감일") LocalDateTime endDate,
        @Schema(description = "남은 일수") long daysLeft,
        
        @Schema(description = "답변 내용") String answerContent,
        
        @Schema(description = "답변 등록일 (답변이 없으면 null)")
        LocalDateTime answeredAt,

        @Schema(description = "답변 수정일 (null이 아니면 프론트엔드에서 '수정됨' 라벨 표시)")
        LocalDateTime answerUpdatedAt,

        @Schema(description = "내가 동의했는지 여부") boolean isAgreed,
        @Schema(description = "내 동의 메시지") String mySignatureMessage,

        @Schema(description = "내가 작성한 청원인지 여부") 
        boolean isMine,
        
        @Schema(description = "이미지 URL 목록 (상세 조회 시에만 포함)") 
        List<String> imageUrls,
        
        @Schema(description = "대표(썸네일) 이미지 URL") 
        String thumbnailUrl
) {
    // [공통 로직] 기본 정보 계산
    private static PetitionResponseDtoBuilder baseBuilder(Petition petition, boolean isAgreed, String mySignatureMessage, boolean isMine) {
        long daysLeft = ChronoUnit.DAYS.between(LocalDateTime.now(), petition.getEndDate());
        double percentage = (double) petition.getSignatureCount() / petition.getSignatureGoal() * 100.0;

        String thumbnailUrl = null;
        if (!petition.getImages().isEmpty()) {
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
                .authorNickname("익명")
                .createdAt(petition.getCreatedAt())
                .startDate(petition.getStartDate())
                .endDate(petition.getEndDate())
                .daysLeft(Math.max(daysLeft, 0)) // 음수 방지 처리
                .answerContent(petition.getAnswerContent())
                .answeredAt(petition.getAnsweredAt())
                .answerUpdatedAt(petition.getAnswerUpdatedAt())
                .isAgreed(isAgreed)
                .mySignatureMessage(mySignatureMessage)
                .isMine(isMine)
                .thumbnailUrl(thumbnailUrl);
    }

    // 1. [기존 유지] 단순 변환용
    public static PetitionResponseDto fromForList(Petition petition) {
        String cleanedContent = petition.getContent().replaceAll("\\s+", " ").trim();
        String preview = cleanedContent.length() > 100 ? cleanedContent.substring(0, 100) + "..." : cleanedContent;

        return baseBuilder(petition, false, null, false)
                .content(null)
                .imageUrls(null)
                .preview(preview)
                .build();
    }

    // 2. [상세용]
    public static PetitionResponseDto fromForDetail(Petition petition, boolean isAgreed, String mySignatureMessage, boolean isMine) {
        List<String> imageUrls = petition.getImages().stream()
                .sorted(Comparator.comparing(PetitionImage::getImageOrder))
                .map(PetitionImage::getImageUrl)
                .collect(Collectors.toList());

        return baseBuilder(petition, isAgreed, mySignatureMessage, isMine)
                .content(petition.getContent())
                .imageUrls(imageUrls)
                .preview(null)
                .build();
    }

    // 3. [신규/최적화] QueryDSL DTO 전용 맵핑 (메모리 로드 방지)
    public static PetitionResponseDto fromQueryDto(PetitionListQueryDto dto) {
        long daysLeft = ChronoUnit.DAYS.between(LocalDateTime.now(), dto.getEndDate());
        double percentage = (double) dto.getSignatureCount() / dto.getSignatureGoal() * 100.0;

        return PetitionResponseDto.builder()
                .petitionId(dto.getPetitionId())
                .title(dto.getTitle())
                .preview(dto.getPreview()) // DB에서 이미 잘라온 preview 매핑
                .category(dto.getCategory())
                .status(dto.getStatus())
                .signatureCount(dto.getSignatureCount())
                .signatureGoal(dto.getSignatureGoal())
                .percentage(Math.min(percentage, 100.0))
                .authorNickname("익명")
                .createdAt(dto.getCreatedAt())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .daysLeft(Math.max(daysLeft, 0))
                .isAgreed(false) // 목록에서는 동의 여부 로드하지 않음 (N+1 방지)
                .isMine(false)
                .thumbnailUrl(dto.getThumbnailUrl()) // JOIN으로 가져온 썸네일 매핑
                .build();
    }
}