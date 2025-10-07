package com.campusya.domain.character;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.CharacterImageType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 마스코트의 이미지를 관리하는 엔티티입니다.
 * 홈 화면, AI 채팅 등 사용 위치에 따라 다른 이미지를 가질 수 있습니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CharacterImage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "character_image_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CharacterImageType type;

    @Column(nullable = false)
    private String imageUrl;

    @Builder
    public CharacterImage(Character character, CharacterImageType type, String imageUrl) {
        this.character = character;
        this.type = type;
        this.imageUrl = imageUrl;
    }
}