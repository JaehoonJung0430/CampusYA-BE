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

    @Builder
    public UserTermAgreement(User user, Term term, String ipAddress, String userAgent) {
        this.user = user;
        this.term = term;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.agreedAt = LocalDateTime.now();
        this.isAgreed = true; // 처음 생성 시에는 무조건 동의(true) 상태
    }

    // 동의 상태를 토글(변경)하는 비즈니스 메서드
    public void toggleConsent(boolean isAgreedNow, String ipAddress, String userAgent) {
        this.isAgreed = isAgreedNow;
        this.updatedAt = LocalDateTime.now();
        this.ipAddress = ipAddress; // 철회/재동의 시점의 IP 업데이트 (증거 갱신)
        this.userAgent = userAgent;
    }
}