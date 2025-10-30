package com.campusya.dto.home;

import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.user.UserResponseDto; // 👈 User DTO 재사용
import lombok.Builder;

import java.util.List;

@Builder
public record HomeResponseDto(
        UserResponseDto userInfo, // 👈 1. 사용자 정보 (users/me와 동일)
        String aiGreeting, // 👈 2. AI 인사말
        List<NoticeListResponseDto> recentNotices, // 👈 3. 최신 공지
        List<BoardHomeDto> boards // 👈 4. 게시판 + 최신 글
) {
}