package com.campusya.dto.board;

import com.campusya.domain.board.Board;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.List;
import java.util.Map;

@Builder
public record BoardResponseDto(
        @Schema(description = "게시판 고유 ID")
        Long boardId,

        @Schema(description = "게시판 이름")
        String name,

        @Schema(description = "게시판 설명")
        String description,
        
        @Schema(description = "입력 폼 템플릿 (JSON)", example = "[{\"key\": \"rating\", \"type\": \"star\"}]")
        List<Map<String, Object>> inputTemplate, // 👈 [추가] 동적 폼용

        @Schema(description = "현재 유저가 핀(고정) 했는지 여부")
        boolean isPinned // 👈 [추가] UI 별표 표시용
) {
    public static BoardResponseDto from(Board board, boolean isPinned) {
        return BoardResponseDto.builder()
                .boardId(board.getId())
                .name(board.getName())
                .description(board.getDescription())
                .inputTemplate(board.getInputTemplate())
                .isPinned(isPinned)
                .build();
    }
}