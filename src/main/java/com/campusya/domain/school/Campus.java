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

    @Builder
    public Campus(School school, String name, CampusType type, String noticeBoardUrl, Boolean isCrawlingAllowed) {
        this.school = school;
        this.name = name;
        this.type = type != null ? type : CampusType.GENERAL; // 기본값 GENERAL
        this.noticeBoardUrl = noticeBoardUrl;
        this.isCrawlingAllowed = isCrawlingAllowed;
    }
}