package com.campusya.domain.ai;

import com.campusya.domain.character.Character;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiChatRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_room_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 이 채팅방이 생성될 때 선택된 캐릭터 (박제용)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String summary; // 대화 맥락 요약본

    private Boolean isPinned = false;
    
    private String lastMessageContent; // 목록 미리보기용

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt; // 정렬 기준 (최신 대화순)

    @Builder
    public AiChatRoom(User user, Character character, String title) {
        this.user = user;
        this.character = character;
        this.title = title;
        this.isPinned = false;
    }

    public void updateTitle(String title) {
        this.title = title;
    }
    
    public void updateSummary(String summary) {
        this.summary = summary;
    }

    public void updateLastMessage(String content) {
        this.lastMessageContent = content;
    }

    public void togglePin() {
        this.isPinned = !this.isPinned;
    }
}