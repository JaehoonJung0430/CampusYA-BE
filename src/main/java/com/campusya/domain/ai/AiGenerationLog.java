package com.campusya.domain.ai;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 생성 로그 엔티티 (Analytics Layer)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiGenerationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long id;

    // UNIQUE 제약조건 해제됨 (1개의 메시지에 ROUTER, CHAT 등 여러 로그 매핑 가능)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id")
    private AiChatMessage message;

    @Column(nullable = false)
    private String taskType; // "CHAT", "ROUTER", "SUMMARY", "TITLE_GEN"

    private String experimentName;
    private String experimentGroup;

    @Column(nullable = false)
    private String modelProvider;

    @Column(nullable = false)
    private String modelVersion;

    @Column(nullable = false)
    private String promptVersion;

    // DB의 numeric(3,2) 타입과 완벽히 호환되도록 BigDecimal 사용
    private BigDecimal temperature;
    
    private String ragStrategy;

    // 👇 [수정됨] Hibernate 6 최신 규격에 맞춰 String을 JSONB로 자동 직렬화/역직렬화 하도록 지정
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String retrievedSources;

    @Column(nullable = false)
    private Integer latencyMs;

    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;

    @CreatedDate
    private LocalDateTime createdAt;

    @Builder
    public AiGenerationLog(AiChatMessage message, String taskType, String experimentName, String experimentGroup,
                           String modelProvider, String modelVersion, String promptVersion, BigDecimal temperature,
                           String ragStrategy, String retrievedSources, Integer latencyMs,
                           Integer promptTokens, Integer completionTokens, Integer totalTokens) {
        this.message = message;
        this.taskType = taskType;
        this.experimentName = experimentName;
        this.experimentGroup = experimentGroup;
        this.modelProvider = (modelProvider != null) ? modelProvider : "google";
        this.modelVersion = modelVersion;
        this.promptVersion = promptVersion;
        this.temperature = temperature;
        this.ragStrategy = ragStrategy;
        this.retrievedSources = retrievedSources;
        this.latencyMs = latencyMs;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
    }
}