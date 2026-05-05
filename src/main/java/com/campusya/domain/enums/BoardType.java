package com.campusya.domain.enums;

/**
 * 게시판의 성격을 정의하는 Enum
 * 게시판 목록 조회 시 정렬 우선순위 및 자동 핀(Auto-Pin) 여부를 결정하는 주요 기준이 됩니다.
 */
public enum BoardType {
    ESSENTIAL,  // 필수 고정 게시판 (공지사항 등, Auto-pin 대상)
    MAJOR,      // 학과 게시판 (Auto-pin 대상, 정렬 시 최하단으로 밀어냄)
    GRADE,      // 학년 게시판 (Auto-pin 대상)
    GENERAL,    // 일반 게시판 (유저 선택 사항, Auto-pin 아님)

    // 👇 [신규 추가] 유저가 직접 생성한 커스텀 게시판
    // TODO: 추후 유저 생성 게시판 기능 추가 시 정렬 기준(우선순위 등) 변경 및 관련 비즈니스 로직 연동 예정
    USER_CUSTOM
}