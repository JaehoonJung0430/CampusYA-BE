// src/main/java/com/campusya/domain/enums/PetitionStatus.java
package com.campusya.domain.enums;

public enum PetitionStatus {
    ONGOING,  // 진행중 (서명 받는 중)
    EXPIRED,  // 만료 (목표 달성 실패)
    WAITING,  // 답변 대기 (목표 달성 성공)
    ANSWERED  // 답변 완료
}