package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.BoardResponseDto;
import com.campusya.service.BoardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Board", description = "게시판(커뮤니티) 목록 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/boards")
public class BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시판 목록 조회", description = "현재 로그인한 사용자의 **소속 캠퍼스**에 해당하는 모든 게시판 목록을 조회합니다. (GET /home의 'boards' 필드와 유사)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "게시판 목록 조회 성공"),
            @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping
    public ResponseEntity<List<BoardResponseDto>> getBoards() {
        List<BoardResponseDto> boards = boardService.getBoards();
        return ResponseEntity.ok(boards);
    }
}