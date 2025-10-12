package com.campusya.domain.notice;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학교 공지사항을 나타내는 엔티티입니다.
 * 각 공지사항은 특정 캠퍼스에 종속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notice_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private String originalUrl;

    @Builder
    public Notice(Campus campus, String title, String content, String originalUrl) {
        this.campus = campus;
        this.title = title;
        this.content = content;
        this.originalUrl = originalUrl;
    }
}