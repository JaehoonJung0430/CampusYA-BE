package com.campusya.dto.ai;

import com.campusya.domain.enums.AiActionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * [V2 전용] AI 스트리밍 대화 요청 DTO
 * 기존 AiAskRequestDto에서 actionType 필드가 추가되어, 사용자의 요청 의도(신규, 재생성, 수정)를 명확히 구분합니다.
 */
public record AiStreamRequestDto(
        @Schema(description = "채팅방 ID (null이면 새 방 생성)", example = "1")
        Long roomId,

        @Schema(description = "부모 메시지 ID (null이면 해당 방의 최신 메시지에 이어가거나 새 방 첫 메시지)", example = "105")
        Long parentMessageId,

        @NotBlank(message = "질문 내용은 필수입니다.")
        @Schema(description = "사용자의 질문 내용", example = "이번 학기 교환학생 신청 기한이 언제야?")
        String question,

        @NotNull(message = "액션 타입(NEW, REGENERATE, EDIT)은 필수입니다.")
        @Schema(description = "대화 요청의 성격 (신규 질문, 답변 재생성, 과거 질문 수정)", example = "NEW")
        AiActionType actionType,

        @Schema(description = "강제 검색 여부 (라우터의 판단을 무시하고 무조건 RAG 검색을 수행할지 여부)", example = "false")
        Boolean forceSearch,

        @Schema(description = "문맥으로 고정할 공지사항 ID (선택: 사용자가 현재 보고 있는 화면)", example = "10")
        Long refNoticeId,

        @Schema(description = "문맥으로 고정할 게시글 ID (선택: 사용자가 현재 보고 있는 화면)", example = "55")
        Long refPostId,

        @Schema(description = "문맥으로 고정할 청원 ID (선택: 사용자가 현재 보고 있는 화면)", example = "7")
        Long refPetitionId
) {}