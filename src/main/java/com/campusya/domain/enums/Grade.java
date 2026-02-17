package com.campusya.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Grade {
    A_PLUS("A+", 4.5),
    A_ZERO("A0", 4.0),
    B_PLUS("B+", 3.5),
    B_ZERO("B0", 3.0),
    C_PLUS("C+", 2.5),
    C_ZERO("C0", 2.0),
    D_PLUS("D+", 1.5),
    D_ZERO("D0", 1.0),
    F("F", 0.0),
    P("P", 0.0),   // Pass (이수 학점 O, 평점 계산 X)
    NP("NP", 0.0); // Non-Pass (이수 학점 X, 평점 계산 X)

    private final String label;
    private final double score;

    // 평점 평균(GPA) 계산 시 분모(신청 학점)에 포함되는지 여부
    public boolean isCalculationIncluded() {
        return this != P && this != NP;
    }

    // 이수 학점(Earned Credits)으로 인정되는지 여부
    public boolean isCreditAcknowledged() {
        return this != F && this != NP;
    }
}