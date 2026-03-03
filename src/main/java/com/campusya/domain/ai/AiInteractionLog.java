package com.campusya.domain.ai;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 유저 행동 추적 로그 엔티티 (Analytics Layer)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiInteractionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "interaction_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private AiChatMessage message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String actionType; // "SOURCE_CLICK", "COPY_TEXT" 등

    @Column(columnDefinition = "jsonb")
    private String actionMetadata;

    @CreatedDate
    private LocalDateTime createdAt;

    @Builder
    public AiInteractionLog(AiChatMessage message, User user, String actionType, String actionMetadata) {
        this.message = message;
        this.user = user;
        this.actionType = actionType;
        this.actionMetadata = actionMetadata;
    }
}