package com.campusya.domain.enums;

public enum UserType {
    UNDERGRAD,  // 학부생
    GRAD,       // 대학원생
    PROFESSOR,  // 교수
    STAFF,      // 교직원
    ETC         // 기타 (현재 MVP에서는 사용되지 않을 수 있으나 확장성을 위해 포함)
}