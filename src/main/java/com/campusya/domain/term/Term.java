package com.campusya.domain.term;

import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.campusya.domain.enums.TermCategory;

@Entity
@Getter
@Table(name = "terms")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Term extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "term_id")
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(length = 500)
    private String linkUrl;

    @Column(nullable = false)
    private Boolean isRequired;

    @Column(nullable = false, length = 50)
    private String version;

    @Column(nullable = false)
    private Boolean isActive = true;

    // 프론트엔드 노출 순서 제어용 (10, 20, 30...)
    @Column(nullable = false)
    private Integer displayOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TermCategory category;

    @Builder
    public Term(String title, String content, String linkUrl, Boolean isRequired, String version, Boolean isActive, Integer displayOrder, TermCategory category) {
        this.title = title;
        this.content = content;
        this.linkUrl = linkUrl;
        this.isRequired = isRequired;
        this.version = version;
        this.isActive = (isActive != null) ? isActive : true;
        this.displayOrder = (displayOrder != null) ? displayOrder : 0;
        this.category = category;
    }
}