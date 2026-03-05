package com.campusya.domain.ai;

import com.campusya.domain.character.Character;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.AiSourceType;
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

    private Boolean isPinned = false;

    // 목록 조회 성능 최적화를 위한 최신 메시지 캐싱 컬럼
    private String lastMessageContent;

    @Enumerated(EnumType.STRING)
    private AiSourceType sourceType;

    private Long sourceId;

    /**
     * 장기 대화 컨텍스트 유지를 위한 대화 내역 요약본 (Hybrid Context 전략)
     * - 매번 수십 개의 과거 메시지를 DB에서 조회해 LLM에 넘기면 토큰 낭비 및 Latency가 증가합니다.
     * - 일정 주기(또는 비동기)로 과거 대화를 요약하여 이 컬럼에 캐싱해둡니다.
     */
    @Column(columnDefinition = "text")
    private String contextSummary;

    @Builder
    public AiChatRoom(User user, Character character, String title, AiSourceType sourceType, Long sourceId) {
        this.user = user;
        this.character = character;
        this.title = title;
        this.isPinned = false;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
    }

    public void togglePin() {
        this.isPinned = !this.isPinned;
    }

    public void updateTitle(String title) {
        this.title = title;
    }

    // 더티 체킹용 업데이트 메서드
    public void updateLastMessage(String content) {
        this.lastMessageContent = content;
    }

    /**
     * 대화 요약본 업데이트 메서드 (도메인 주도 설계 - 객체 상태 변경)
     * @param contextSummary 새롭게 생성된 대화 요약본 텍스트
     */
    public void updateContextSummary(String contextSummary) {
        this.contextSummary = contextSummary;
    }
}