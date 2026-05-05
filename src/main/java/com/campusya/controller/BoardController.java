package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.BoardListResponseDto;
import com.campusya.dto.board.BoardResponseDto;
import com.campusya.domain.enums.BoardType;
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

@Tag(name = "Board", description = "게시판(커뮤니티) 목록 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/boards")
public class BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시판 목록 조회 및 필터링", 
               description = "커뮤니티 탭에 필요한 게시판 목록을 조회합니다. 필터링과 개수 제한이 가능하며, 게시글이 많은 순으로 정렬됩니다. (단, MAJOR 타입은 최하단 정렬)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping
    public ResponseEntity<List<BoardListResponseDto>> getBoards(
            @Parameter(description = "검색할 게시판 이름 (선택 사항)", example = "장터")
            @RequestParam(required = false) String query,
            @Parameter(description = "필터링 (all, pinned, unpinned)", example = "unpinned")
            @RequestParam(required = false, defaultValue = "all") String filter,
            
            // 타입 다중 필터링 파라미터 및 Auto-pin 정책 명시
            @Parameter(description = "게시판 타입 필터링 (다중 선택 가능, 파라미터 생략 시 전체 조회).<br>" +
                                   "- **ESSENTIAL**: 필수 고정 게시판 (Auto-pin)<br>" +
                                   "- **MAJOR**: 학과 게시판 (Auto-pin, 리스트 최하단에 배치됨)<br>" +
                                   "- **GRADE**: 학년 게시판 (Auto-pin)<br>" +
                                   "- **GENERAL**: 일반 게시판 (Auto-pin 미적용, 유저가 직접 핀 설정 필요)<br>" +
                                   "- USER_CUSTOM: 유저 생성 게시판 - 현재는 존재하지 않는 기능. 추후 기능 추가 시 사용 예정")
            @RequestParam(required = false) List<BoardType> types,
            
            @Parameter(description = "반환할 게시판 개수 제한 (주로 unpinned 섹션용)", example = "5")
            @RequestParam(required = false) Integer limit
    ) {
        // 서비스 호출 시 types 파라미터 추가 전달
        List<BoardListResponseDto> boards = boardService.getBoards(query, filter, types, limit);
        return ResponseEntity.ok(boards);
    }

    @Operation(summary = "게시판 상세 조회 (글쓰기 양식 조회)", 
               description = "특정 게시판의 상세 정보를 조회합니다. **글쓰기 화면 진입 시** 이 API를 호출하여 `inputTemplate`을 받아오세요.")
    @GetMapping("/{boardId}")
    public ResponseEntity<BoardResponseDto> getBoardDetail(@PathVariable Long boardId) {
        BoardResponseDto board = boardService.getBoardDetail(boardId);
        return ResponseEntity.ok(board);
    }

    @Operation(summary = "게시판 핀(고정) 토글", description = "특정 게시판을 즐겨찾기에 고정하거나 해제합니다.")
    @PostMapping("/{boardId}/pin")
    public ResponseEntity<Void> toggleBoardPin(@PathVariable Long boardId) {
        boardService.toggleBoardPin(boardId);
        // ResponseEntity.build() 대신 ResponseEntity.ok().build() 사용
        return ResponseEntity.ok().build();
    }
}