package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.BoardListResponseDto; // 👈 [필수] Import 추가
import com.campusya.dto.board.BoardResponseDto;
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

    @Operation(summary = "게시판 목록 조회 및 검색", 
               description = "소속 캠퍼스의 게시판 목록을 조회합니다. `query`로 이름 검색이 가능합니다.\n\n" +
                             "**[변경됨]** 목록 조회 시 데이터 최적화를 위해 `inputTemplate`은 반환하지 않습니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping
    public ResponseEntity<List<BoardListResponseDto>> getBoards(
            @Parameter(description = "검색할 게시판 이름 (선택 사항)", example = "장터")
            @RequestParam(required = false) String query
    ) {
        List<BoardListResponseDto> boards = boardService.getBoards(query);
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
        return ResponseEntity.ok().build();
    }
}