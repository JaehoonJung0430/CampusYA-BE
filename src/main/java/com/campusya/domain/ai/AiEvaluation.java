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
 * AI 정성 평가 엔티티 (Analytics Layer)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "evaluation_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private AiChatMessage message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private Boolean isLiked; // true: 좋아요, false: 싫어요

    private String reasonCode; // Enum String 형태: HALLUCINATION, OUTDATED 등

    @Column(columnDefinition = "TEXT")
    private String comment;

    @CreatedDate
    private LocalDateTime createdAt;

    @Builder
    public AiEvaluation(AiChatMessage message, User user, Boolean isLiked, String reasonCode, String comment) {
        this.message = message;
        this.user = user;
        this.isLiked = isLiked;
        this.reasonCode = reasonCode;
        this.comment = comment;
    }
}