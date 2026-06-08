package com.campusya.controller.v2;

import com.campusya.domain.enums.BoardType;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.BoardListResponseDto;
import com.campusya.service.BoardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "V2 Board", description = "V2 게시판 목록 API (외부인 공개용)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/v2/campuses/{campusId}/boards")
public class V2BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시판 목록 조회 및 필터링", 
               description = "캠퍼스별 커뮤니티 탭에 필요한 게시판 목록을 조회합니다. 필터링과 개수 제한이 가능하며, 게시글이 많은 순으로 정렬됩니다. (단, MAJOR 타입은 최하단 정렬)\n" +
                             "🚨 **주의:** 외부인(비로그인) 조회용이므로, 'isPinned(즐겨찾기 여부)' 등은 모두 기본값(false)으로 반환됩니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 캠퍼스 정보", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping
    public ResponseEntity<List<BoardListResponseDto>> getBoards(
            @Parameter(description = "조회할 캠퍼스 ID", example = "1")
            @PathVariable Long campusId,
            
            @Parameter(description = "검색할 게시판 이름 (선택 사항)", example = "장터")
            @RequestParam(required = false) String query,
            
            @Parameter(description = "필터링 (all, pinned, unpinned) - 외부인은 pinned가 무의미하므로 all 또는 unpinned 사용 권장", example = "unpinned")
            @RequestParam(required = false, defaultValue = "all") String filter,
            
            @Parameter(description = "게시판 타입 필터링 (다중 선택 가능, 파라미터 생략 시 전체 조회).<br>" +
                                   "- **ESSENTIAL**: 필수 고정 게시판 (Auto-pin)<br>" +
                                   "- **MAJOR**: 학과 게시판 (Auto-pin, 리스트 최하단에 배치됨)<br>" +
                                   "- **GRADE**: 학년 게시판 (Auto-pin)<br>" +
                                   "- **GENERAL**: 일반 게시판 (Auto-pin 미적용, 유저가 직접 핀 설정 필요)")
            @RequestParam(required = false) List<BoardType> types,
            
            @Parameter(description = "반환할 게시판 개수 제한 (주로 unpinned 섹션용)", example = "5")
            @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(boardService.getBoardsV2(campusId, query, filter, types, limit));
    }

    /*
     * 🚨 [기획/보안 정책] 외부인(비로그인) 게시판 상세(글쓰기 폼) 및 핀 토글 차단
     * @Operation(summary = "게시판 상세 조회 (정책상 비활성화)", description = "특정 게시판의 상세 정보를 조회합니다.")
     * @GetMapping("/{boardId}")
     * ...
     */
}