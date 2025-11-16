// src/main/java/com/campusya/domain/ai/AiHistory.java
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
 * 사용자와 AI 간의 질문/답변 대화 기록을 저장하는 엔티티입니다.
 * 이 엔티티는 수정되지 않으므로 BaseEntity를 상속하지 않고 createdAt만 직접 관리합니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class AiHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ai_history_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Lob
    @Column(nullable = false)
    private String question;

    @Lob
    @Column(nullable = false)
    private String answer;

    /**
     * [신규] RAG로 참조한 출처 목록 (List<AiSourceDto>를 JSON 문자열로 저장)
     */
    @Lob
    private String sources;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public AiHistory(User user, String question, String answer, String sources) { // 👈 [수정] sources 추가
        this.user = user;
        this.question = question;
        this.answer = answer;
        this.sources = sources; // 👈 [수정]
    }
}