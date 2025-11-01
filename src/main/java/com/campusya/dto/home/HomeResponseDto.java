package com.campusya.dto.home;

import com.campusya.dto.board.BoardResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.user.UserResponseDto;
import io.swagger.v3.oas.annotations.media.Schema; // 👈 임포트
import lombok.Builder;

import java.util.List;

@Builder
public record HomeResponseDto(
        @Schema(description = "사용자 정보. 앱의 '전역 상태(Global State)'에 저장하여 재활용하세요.")
        UserResponseDto userInfo,

        @Schema(description = "AI 캐릭터의 랜덤 인사말")
        String aiGreeting,
        
        @Schema(description = "최신 공지사항 목록 (최대 5개)")
        List<NoticeListResponseDto> recentNotices,
        
        @Schema(description = "게시판 목록 (최신 글 제목 1개 포함)")
        List<BoardHomeDto> boards
) {
}