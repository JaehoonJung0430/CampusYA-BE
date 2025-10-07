package com.campusya.domain.ai;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI API 호출 시 사용된 토큰 양을 기록하는 로그 엔티티입니다.
 * 일일 사용량 제한, 비용 관리 등에 사용될 수 있습니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiUsageLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "usage_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ai_history_id", nullable = false)
    private AiHistory aiHistory;

    private Integer promptTokens = 0;
    private Integer completionTokens = 0;
    private Integer totalTokens = 0;

    @Column(nullable = false)
    private LocalDate usageDate;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public AiUsageLog(User user, AiHistory aiHistory, Integer promptTokens, Integer completionTokens, Integer totalTokens) {
        this.user = user;
        this.aiHistory = aiHistory;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
        this.usageDate = LocalDate.now();
    }
}