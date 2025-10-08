package com.campusya.domain.character;

import com.campusya.domain.character.Character;
import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자가 로그인 된 HOME 화면에 처음 진입했을 때 보여줄 인사말을 관리하는 엔티티입니다.
 * 여러 인사말 중 랜덤 또는 우선순위에 따라 노출될 수 있습니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiGreeting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "greeting_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @Column(nullable = false)
    private String message;

    private Integer priority = 0; // 노출 우선순위 (높을수록 우선)

    private Boolean isActive = true; // 활성화 여부

    @Builder
    public AiGreeting(Character character, String message, Integer priority, Boolean isActive) {
        this.character = character;
        this.message = message;
        this.priority = priority;
        this.isActive = isActive;
    }
}