package com.campusya.domain.ai;

import com.campusya.domain.character.Character;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AiSourceType; // 👈 추가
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

    private String lastMessageContent;

    @Column(columnDefinition = "TEXT")
    private String summary;

    private Boolean isPinned = false;

    // 👇 [신규] 연결된 소스 정보 추가
    @Enumerated(EnumType.STRING)
    private AiSourceType sourceType;

    private Long sourceId;

    @Builder
    public AiChatRoom(User user, Character character, String title, AiSourceType sourceType, Long sourceId) {
        this.user = user;
        this.character = character;
        this.title = title;
        this.isPinned = false;
        // 👇 소스 정보 초기화
        this.sourceType = sourceType;
        this.sourceId = sourceId;
    }

    public void updateLastMessage(String content) {
        this.lastMessageContent = content;
    }

    public void updateSummary(String summary) {
        this.summary = summary;
    }

    public void togglePin() {
        this.isPinned = !this.isPinned;
    }

    public void updateTitle(String title) {
        this.title = title;
    }
}