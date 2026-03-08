package com.campusya.domain.ai;

import com.campusya.domain.user.User;
import com.campusya.dto.ai.AiUserContextDto;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(uniqueConstraints = {@UniqueConstraint(columnNames = {"message_id", "user_id"})})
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

    @Column(nullable = false)
    private Boolean isLiked; 

    private String reasonCode; 

    @Column(columnDefinition = "TEXT")
    private String comment;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private AiUserContextDto userContext;

    @CreatedDate
    private LocalDateTime createdAt;

    @Builder
    public AiEvaluation(AiChatMessage message, User user, Boolean isLiked, String reasonCode, String comment, AiUserContextDto userContext) {
        this.message = message;
        this.user = user;
        this.isLiked = isLiked;
        this.reasonCode = reasonCode;
        this.comment = comment;
        this.userContext = userContext; // String -> AiUserContextDto 타입 일치 완료
    }

    public void updateEvaluation(Boolean isLiked, String reasonCode, String comment, AiUserContextDto userContext) {
        this.isLiked = isLiked;
        this.reasonCode = reasonCode;
        this.comment = comment;
        this.userContext = userContext; // String -> AiUserContextDto 타입 일치 완료
    }
}