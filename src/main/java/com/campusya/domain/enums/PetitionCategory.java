package com.campusya.domain.enums;

public enum PetitionCategory {
    FACILITY("시설"),
    ACADEMIC("학사"),
    WELFARE("복지"),
    FINANCE("재정/회계"),
    HUMAN_RIGHTS("인권/성평등"),
    ETC("기타");

    private final String description;

    PetitionCategory(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}