package com.campusya.domain.character;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 각 캠퍼스별 AI 마스코트(캐릭터)의 정보를 정의하는 엔티티입니다.
 * AI 답변의 기반이 되는 성격, 톤앤매너 등을 포함합니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Character extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "character_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false)
    private String name;

    private String personality; // AI의 성격 (예: 창의적, 명랑함)

    private String tone; // AI의 말투 (예: 친근한 반말, 전문적인 존댓말)

    @Builder
    public Character(Campus campus, String name, String personality, String tone) {
        this.campus = campus;
        this.name = name;
        this.personality = personality;
        this.tone = tone;
    }
}