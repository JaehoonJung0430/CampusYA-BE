package com.campusya.domain.school;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.CampusType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 캠퍼스 정보를 나타내는 엔티티입니다.
 * 특정 School에 소속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Campus extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "campus_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CampusType type;

    private String noticeBoardUrl;

    private Boolean isCrawlingAllowed;

    // 캠퍼스(학교) 약어 (예: "홍대", "고대")
    @Column(nullable = false, length = 20)
    private String shortName;

    // 캠퍼스별 청원 진행 기간 (일 단위)
    @Column(nullable = false)
    private Integer petitionDurationDays;

    // 캠퍼스별 청원 목표 달성 기준 인원
    @Column(nullable = false)
    private Integer petitionThreshold;

    @Builder
    public Campus(School school, String name, CampusType type, String noticeBoardUrl, Boolean isCrawlingAllowed, String shortName, Integer petitionDurationDays, Integer petitionThreshold) {
        this.school = school;
        this.name = name;
        this.type = type != null ? type : CampusType.GENERAL; // 기본값 GENERAL
        this.noticeBoardUrl = noticeBoardUrl;
        this.isCrawlingAllowed = isCrawlingAllowed;
        this.shortName = shortName != null ? shortName : name.substring(0, 2); // 예비용 기본값 (이름의 앞 2글자)
        
        // 값이 주어지지 않았을 경우의 기본 정책 (안전장치)
        this.petitionDurationDays = petitionDurationDays != null ? petitionDurationDays : 30;
        this.petitionThreshold = petitionThreshold != null ? petitionThreshold : 100;
    }
}