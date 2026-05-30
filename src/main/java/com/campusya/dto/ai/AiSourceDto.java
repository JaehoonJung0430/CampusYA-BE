package com.campusya.dto.ai;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.petition.Petition;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Builder
public record AiSourceDto(
        @Schema(description = "원본 콘텐츠의 타입", example = "POST")
        AiSourceType sourceType,

        @Schema(description = "원본 콘텐츠의 고유 ID", example = "101")
        Long targetId,

        @Schema(description = "원본 콘텐츠의 제목", example = "교환학생 후기입니다.")
        String title,

        @Schema(description = "원본 콘텐츠 내용 (요약됨 혹은 전체)", example = "내용입니다...")
        String content,

        @Schema(description = "원본 콘텐츠로 바로 이동할 수 있는 URL")
        String originalUrl,

        @Schema(description = "메타 정보 (날짜, 상태, 좋아요 수 등)", example = "2024-11-29 작성 | 좋아요 10개")
        String metaInfo
) {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    // 토큰 절약을 위해 본문 길이를 제한하는 헬퍼 메서드 (약 500자)
    private static String truncate(String text) {
        if (text == null) return "";
        return text.length() > 500 ? text.substring(0, 500) + "..." : text;
    }

    // --- [1] 게시글 (Post) 변환 ---
    public static AiSourceDto from(Post post, boolean isFullContent) {
        // 전체 모드면 자르지 않고, 아니면 truncate 적용
        String finalContent = isFullContent ? post.getContent() : truncate(post.getContent());

        String boardName = "(알 수 없음)";
        try {
            if (post.getBoard() != null && post.getBoard().getName() != null) boardName = post.getBoard().getName();
        } catch (Exception ignored) {}

        String meta = String.format("%s | 게시판: %s | 좋아요 %d개", 
            post.getCreatedAt().format(DATE_FMT), boardName, post.getLikeCount());

        return AiSourceDto.builder()
            .sourceType(AiSourceType.POST)
            .targetId(post.getId())
            .title(post.getTitle())
            .content(finalContent)
            .originalUrl(null) // 게시글은 앱 내부 링크이므로 null (필요시 딥링크 적용 가능)
            .metaInfo(meta)
            .build();
    }

    // 기본값 (요약 모드)
    public static AiSourceDto from(Post post) {
        return from(post, false);
    }

    // --- [2] 공지사항 (Notice) 변환 ---
    public static AiSourceDto from(Notice notice, boolean isFullContent) {
        // 요약 모드일 때: DB에 summary가 있으면 그걸 우선 사용, 없으면 content를 잘라서 사용
        String text;
        if (isFullContent) {
            text = notice.getContent();
        } else {
            text = (notice.getSummary() != null && !notice.getSummary().isBlank()) 
                    ? notice.getSummary() 
                    : truncate(notice.getContent());
        }

        String categoryInfo = (notice.getCategory() != null) ? "[" + notice.getCategory() + "] " : "";

        String deptInfo = "공통";
        try {
            if (notice.getDepartments() != null && !notice.getDepartments().isEmpty()) {
                deptInfo = notice.getDepartments().stream().map(d -> {
                    try { return d.getName(); } catch (Exception e) { return "(알 수 없음)"; }
                }).distinct().collect(java.util.stream.Collectors.joining(", "));
            }
        } catch (Exception ignored) {}

        String meta = String.format("%s%s 작성 | 조회 %d | 대상: %s", 
                categoryInfo, notice.getCreatedAt().toLocalDate(), notice.getViewCount(), deptInfo);

        return AiSourceDto.builder()
                .sourceType(AiSourceType.NOTICE)
                .targetId(notice.getId())
                .title(notice.getTitle())
                .content(text)
                .originalUrl(notice.getOriginalUrl())
                .metaInfo(meta)
                .build();
    }

    // 기본값 (요약 모드)
    public static AiSourceDto from(Notice notice) {
        return from(notice, false);
    }

    // --- [3] 청원 (Petition) 변환 ---
    public static AiSourceDto from(Petition petition, boolean isFullContent) {
        // 상태 메타 정보 생성 (D-Day 계산 등)
        String statusInfo = switch (petition.getStatus()) {
            case ONGOING -> String.format("진행중 (D-%d)", 
                    ChronoUnit.DAYS.between(java.time.LocalDateTime.now(), petition.getEndDate()));
            case EXPIRED -> "기간 만료됨";
            case WAITING -> "답변 대기중 (목표 달성)";
            case ANSWERED -> "학교 측 답변 완료";
        };

        String finalContent = isFullContent ? petition.getContent() : truncate(petition.getContent());

        return AiSourceDto.builder()
                .sourceType(AiSourceType.PETITION)
                .targetId(petition.getId())
                .title(petition.getTitle())
                .content(finalContent)
                .originalUrl(null)
                .metaInfo(String.format("%s | 동의 %d명", statusInfo, petition.getSignatureCount()))
                .build();
    }

    // 기본값 (요약 모드)
    public static AiSourceDto from(Petition petition) {
        return from(petition, false);
    }
}