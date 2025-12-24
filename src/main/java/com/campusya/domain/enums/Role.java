package com.campusya.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Role {
    USER("ROLE_USER", "일반 사용자"),
    STUDENT_COUNCIL("ROLE_STUDENT_COUNCIL", "학생회"), // 👈 추가됨
    ADMIN("ROLE_ADMIN", "관리자");

    private final String key;
    private final String title;
}