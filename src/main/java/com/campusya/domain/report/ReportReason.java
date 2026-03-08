package com.campusya.domain.report;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.ReportTargetType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 신고 사유를 미리 정의해두는 엔티티입니다. (예: "욕설/비방", "스팸", "기타")
 * 관리자가 사유를 추가/수정/비활성화할 수 있습니다.
 * * [수정사항] AI 신고(3-Depth) 처리를 위해 계층형(Tree) 구조로 확장되었습니다.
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

    // 👇 [추가] 계층(Depth) 관리를 위한 레벨 필드 (대분류=1, 소분류=2)
    @Column(nullable = false)
    private Integer level = 1;

    // 👇 [추가] 자기 참조(Self-referencing) 다대일 양방향 연관관계 (부모 사유)
    // 지연 로딩(Lazy Loading)을 통해 N+1 문제를 방지합니다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private ReportReason parent;

    // 👇 [추가] 자식 사유(소분류) 목록
    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReportReason> children = new ArrayList<>();

    @Builder
    public ReportReason(ReportTargetType targetType, String reasonName, String description, Boolean isActive, Integer level, ReportReason parent) {
        this.targetType = targetType;
        this.reasonName = reasonName;
        this.description = description;
        this.isActive = (isActive != null) ? isActive : true;
        this.level = (level != null) ? level : 1;
        this.parent = parent;
    }

    // 연관관계 편의 메서드 (관리자 기능 등에서 사유 추가 시 사용)
    public void addChildReason(ReportReason child) {
        this.children.add(child);
        child.setParent(this);
    }

    private void setParent(ReportReason parent) {
        this.parent = parent;
    }
}