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

    // 👇 [수정] 기존 AiHistory 대신 채팅방(AiChatRoom) ID를 저장합니다.
    // (채팅방이 삭제되더라도 로그는 남아야 할 수도 있으므로 nullable 허용, 혹은 FK 제약조건에 따라 정책 결정)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chat_room_id")
    private AiChatRoom chatRoom;

    @Column(nullable = false)
    private LocalDate usageDate;

    private int promptTokens;     // 입력 토큰 (질문 + RAG 데이터)
    private int completionTokens; // 출력 토큰 (답변)
    private int totalTokens;      // 합계

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public AiUsageLog(User user, AiChatRoom chatRoom, LocalDate usageDate, int promptTokens, int completionTokens, int totalTokens) {
        this.user = user;
        this.chatRoom = chatRoom;
        this.usageDate = usageDate;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
    }
}