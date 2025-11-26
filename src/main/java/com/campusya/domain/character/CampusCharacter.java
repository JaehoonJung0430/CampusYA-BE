package com.campusya.domain.character;

import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CampusCharacter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    // 👇 [추가] 이 캠퍼스에서의 기본 캐릭터 여부
    @Column(nullable = false)
    private Boolean isDefault = false;

    @Builder
    public CampusCharacter(Campus campus, Character character, Boolean isDefault) {
        this.campus = campus;
        this.character = character;
        this.isDefault = (isDefault != null) ? isDefault : false;
    }
}