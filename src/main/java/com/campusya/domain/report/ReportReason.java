package com.campusya.domain.report;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.ReportTargetType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Getter;

/**
 * 신고 사유를 미리 정의해두는 엔티티입니다. (예: "욕설/비방", "스팸", "기타")
 * 관리자가 사유를 추가/수정/비활성화할 수 있습니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportReason extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reason_id")
    private Long id;

    // 이 신고 사유가 어떤 대상(게시글, 댓글, AI_RESPONSE)에 적용될 수 있는지 정의합니다.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportTargetType targetType;

    @Column(nullable = false)
    private String reasonName;

    private String description;

    // 사유를 비활성화하여 사용자가 선택할 수 없도록 처리할 때 사용합니다.
    private Boolean isActive = true;

    @Builder
    public ReportReason(ReportTargetType targetType, String reasonName, String description, Boolean isActive) {
        this.targetType = targetType;
        this.reasonName = reasonName;
        this.description = description;
        this.isActive = isActive;
    }
}