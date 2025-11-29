package com.campusya.dto.ai;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.petition.Petition; // 👈 추가
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.format.DateTimeFormatter;

@Builder
public record AiSourceDto(
        @Schema(description = "원본 콘텐츠의 타입", example = "POST")
        AiSourceType sourceType,

        @Schema(description = "원본 콘텐츠의 고유 ID", example = "101")
        Long targetId,

        @Schema(description = "원본 콘텐츠의 제목", example = "교환학생 후기입니다.")
        String title,

        @Schema(description = "원본 콘텐츠로 바로 이동할 수 있는 URL")
        String originalUrl,

        @Schema(description = "메타 정보 (날짜, 상태 등)", example = "2024-11-29 작성") // 👈 [신규]
        String metaInfo
) {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static AiSourceDto from(Post post) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.POST)
                .targetId(post.getId())
                .title(post.getTitle())
                .originalUrl(null)
                // 💡 [핵심] 게시글은 작성일과 좋아요 수가 중요
                .metaInfo(String.format("%s 작성 | 좋아요 %d개", 
                        post.getCreatedAt().format(DATE_FMT), post.getLikeCount()))
                .build();
    }

    public static AiSourceDto from(Notice notice) {
        return AiSourceDto.builder()
                .sourceType(AiSourceType.NOTICE)
                .targetId(notice.getId())
                .title(notice.getTitle())
                .originalUrl(notice.getOriginalUrl())
                // 💡 [핵심] 공지사항은 날짜가 생명
                .metaInfo(String.format("%s 게시됨", notice.getCreatedAt().format(DATE_FMT)))
                .build();
    }

    // 💡 [추가] 청원 변환 로직 (상태 정보 포함)
    public static AiSourceDto from(Petition petition) {
        String statusInfo = switch (petition.getStatus()) {
            case ONGOING -> String.format("진행중 (D-%d)", 
                    java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDateTime.now(), petition.getEndDate()));
            case EXPIRED -> "기간 만료됨";
            case WAITING -> "답변 대기중 (목표 달성)";
            case ANSWERED -> "학교 측 답변 완료";
        };

        return AiSourceDto.builder()
                .sourceType(AiSourceType.PETITION)
                .targetId(petition.getId())
                .title(petition.getTitle())
                .originalUrl(null) 
                .metaInfo(String.format("%s | 동의 %d명", statusInfo, petition.getSignatureCount()))
                .build();
    }
}