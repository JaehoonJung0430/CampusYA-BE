package com.campusya.domain.ai;

import com.campusya.domain.character.Character;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiChatRoom extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_room_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @Column(length = 50)
    private String title;

    private Boolean isPinned = false;

    // 목록 조회 성능 최적화를 위한 최신 메시지 캐싱 컬럼
    private String lastMessageContent;

    @Enumerated(EnumType.STRING)
    private AiSourceType sourceType;

    private Long sourceId;

    @Builder
    public AiChatRoom(User user, Character character, String title, AiSourceType sourceType, Long sourceId) {
        this.user = user;
        this.character = character;
        this.title = title;
        this.isPinned = false;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
    }

    public void togglePin() {
        this.isPinned = !this.isPinned;
    }

    public void updateTitle(String title) {
        this.title = title;
    }

    // 더티 체킹용 업데이트 메서드
    public void updateLastMessage(String content) {
        this.lastMessageContent = content;
    }
}