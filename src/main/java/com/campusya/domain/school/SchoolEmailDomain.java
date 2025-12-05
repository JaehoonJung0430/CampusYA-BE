package com.campusya.domain.school;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학교 인증에 사용될 이메일 도메인 정보를 나타내는 엔티티입니다.
 * 특정 Campus에 소속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SchoolEmailDomain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "domain_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false, unique = false)
    private String domain;

    @Builder
    public SchoolEmailDomain(Campus campus, String domain) {
        this.campus = campus;
        this.domain = domain;
    }
}
