package com.campusya.domain.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CampusType {
    GENERAL("일반 캠퍼스"), // 서울, 세종 등
    COMMON("공통 캠퍼스"); // 본교, 공통 행정 등

    private final String description;
}