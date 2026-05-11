package com.campusya.domain.term;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "user_term_agreement")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTermAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "agreement_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "term_id", nullable = false)
    private Term term;

    @Column(nullable = false, updatable = false)
    private LocalDateTime agreedAt;

    // 현재 동의 상태 (true: 동의 유지 중, false: 동의 철회됨)
    @Column(nullable = false)
    private Boolean isAgreed;

    // 마지막으로 상태를 변경(철회/재동의)한 시간
    @Column
    private LocalDateTime updatedAt;

    @Column(length = 45)
    private String ipAddress;

    @Column(columnDefinition = "TEXT")
    private String userAgent;

    // 매번 동의를 받는 도메인(예: 청원)의 식별자(ID)를 저장하여 증거 능력 확보
    // 회원가입용 약관처럼 전역적인 동의인 경우 null
    @Column
    private Long targetId;

    @Builder
    public UserTermAgreement(User user, Term term, String ipAddress, String userAgent, Long targetId) {
        this.user = user;
        this.term = term;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.targetId = targetId;
        this.agreedAt = LocalDateTime.now();
        this.isAgreed = true;
    }

    // 동의 상태를 토글(변경)하는 비즈니스 메서드
    public void toggleConsent(boolean isAgreedNow, String ipAddress, String userAgent) {
        this.isAgreed = isAgreedNow;
        this.updatedAt = LocalDateTime.now();
        this.ipAddress = ipAddress; // 철회/재동의 시점의 IP 업데이트 (증거 갱신)
        this.userAgent = userAgent;
    }
}