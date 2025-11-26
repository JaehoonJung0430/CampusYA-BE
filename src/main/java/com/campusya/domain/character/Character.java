package com.campusya.domain.character;

import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "character") // DB 예약어 주의 (보통 characters로 하지만 기존 유지)
public class Character extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "character_id")
    private Long id;

    // 🗑️ [삭제] private Campus campus; (이제 CampusCharacter 테이블이 관리함)

    @Column(nullable = false)
    private String name;

    private String personality;
    private String tone;

    // 👇 [신규] 선택 화면용 정보
    private String selectionImageUrl;
    private String selectionGifUrl;
    private String selectionMessage;
    

    @Builder
    public Character(String name, String personality, String tone, 
                     String selectionImageUrl, String selectionGifUrl, 
                     String selectionMessage, Boolean isDefault) {
        this.name = name;
        this.personality = personality;
        this.tone = tone;
        this.selectionImageUrl = selectionImageUrl;
        this.selectionGifUrl = selectionGifUrl;
        this.selectionMessage = selectionMessage;
    }
}