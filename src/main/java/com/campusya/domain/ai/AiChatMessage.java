package com.campusya.domain.ai;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "message_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chat_room_id", nullable = false)
    private AiChatRoom chatRoom;

    @Column(nullable = false)
    private String role; // "USER" or "ASSISTANT"

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
    
    // RAG 출처 (JSON) - 필요 시 사용 (이번에는 생략하거나 필요하면 추가)
    @Column(columnDefinition = "TEXT")
    private String sources;

    @CreatedDate
    private LocalDateTime createdAt;

    @Builder
    public AiChatMessage(AiChatRoom chatRoom, String role, String content, String sources) {
        this.chatRoom = chatRoom;
        this.role = role;
        this.content = content;
        this.sources = sources;
    }
}