package com.campusya.domain.report;

import com.campusya.domain.enums.ReportStatus;
import com.campusya.domain.enums.ReportTargetType;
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
 * 사용자가 접수한 개별 신고 내역을 저장하는 엔티티입니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User reporter; // 신고한 사용자

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reason_id", nullable = false)
    private ReportReason reason;

    // 신고 대상의 종류 (POST, COMMENT, AI_RESPONSE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportTargetType targetType;

    // 신고 대상의 실제 ID (post_id, comment_id 등)
    @Column(nullable = false)
    private Long targetId;

    @Column(columnDefinition = "TEXT")
    private String description; // 사용자가 직접 작성한 상세 신고 내용

    // 신고 처리 상태 (PENDING, RESOLVED 등)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportStatus status;

    @Column(columnDefinition = "TEXT")
    private String adminNote; // 관리자가 남기는 처리 메모

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt; // 신고 처리 완료 일시

    @Builder
    public Report(User reporter, ReportReason reason, ReportTargetType targetType, Long targetId, String description) {
        this.reporter = reporter;
        this.reason = reason;
        this.targetType = targetType;
        this.targetId = targetId;
        this.description = description;
        this.status = ReportStatus.PENDING; // 최초 생성 시 '접수' 상태
    }
}