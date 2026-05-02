package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.home.HomeResponseDto;
import com.campusya.service.HomeService;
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

@Tag(name = "Home", description = "[deprecated] 앱 실행 시 홈 화면에 필요한 모든 정보를 조회하는 API - 더이상 사용되지 않음")
@RestController
@RequiredArgsConstructor
@RequestMapping("/home")
public class HomeController {

    private final HomeService homeService;

    // @Operation( # 홈이 AI 화면으로 바뀜에 따라 삭제됨. 더이상 사용되지 않음
    //         summary = "홈 화면 종합 정보 조회",
    //         description = """
    //                 앱 실행 시 호출하는 API입니다. (최초 1회 호출 권장)
                    
    //                 반환되는 `userInfo` 객체는 앱의 **'전역 상태(Global State)'**에 저장하여,
    //                 이후 '마이페이지', '공지사항', '커뮤니티' 등 다른 모든 화면에서 재활용하세요.
                    
    //                 `GET /users/me` API는 프로필 수정 후 정보 갱신 등,
    //                 '전역 상태'를 새로고침해야 할 특정 경우에만 다시 호출하는 것을 권장합니다.
    //                 """
    // )
    // @ApiResponses(value = {
    //         @ApiResponse(responseCode = "200", description = "홈 화면 정보 조회 성공"),
    //         @ApiResponse(responseCode = "403", description = "인증 토큰이 유효하지 않은 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
    //         @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    // })
    // @GetMapping
    // public ResponseEntity<HomeResponseDto> getHomeInfo() {
    //     HomeResponseDto response = homeService.getHomeInfo();
    //     return ResponseEntity.ok(response);
    // }
}