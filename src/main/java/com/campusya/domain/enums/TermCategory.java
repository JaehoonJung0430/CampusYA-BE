package com.campusya.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 약관의 사용 도메인(목적)을 구분하는 Enum
 */
@Getter
@RequiredArgsConstructor
public enum TermCategory {
    SIGN_UP("회원가입 약관"),
    COMMUNITY("커뮤니티 이용약관"),
    PETITION_CREATE("청원 작성 약관"),
    PETITION_SIGN("청원 동의(서명) 약관");

    private final String description;
}