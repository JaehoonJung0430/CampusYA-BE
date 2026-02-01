package com.campusya.domain.notice;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import com.campusya.domain.school.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import com.campusya.config.converter.DoubleListToVectorConverter;
import org.hibernate.annotations.ColumnTransformer;

import java.util.List;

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

    // null일 경우 '학교 전체 공지'로 간주합니다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(nullable = false)
    private String title;

    @Column(length = 50)
    private String category;

    @Column(nullable = false, length = 1000)
    private String summary;

    @Column(nullable = false)
    private String originalUrl;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    @ColumnDefault("0")
    private Long viewCount = 0L;

    @Column(nullable = false)
    @ColumnDefault("0")
    private Integer scrapCount = 0;

    @Convert(converter = DoubleListToVectorConverter.class)
    @Column(columnDefinition = "vector(3072)")
    @ColumnTransformer(write = "?::vector")
    private List<Double> embedding;

    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
    }

    @Builder
    public Notice(Campus campus, Department department, String title, String category, String content, String summary, String originalUrl, List<Double> embedding) {
        this.campus = campus;
        this.department = department;
        this.title = title;
        this.category = category;
        this.summary = summary;
        this.originalUrl = originalUrl;
        this.embedding = embedding;
        this.content = content;
        this.viewCount = 0L;
        this.scrapCount = 0;
    }

    public void increaseViewCount() {
        this.viewCount++;
    }

    public void increaseScrapCount() {
        this.scrapCount++;
    }

    public void decreaseScrapCount() {
        if (this.scrapCount > 0) {
            this.scrapCount--;
        }
    }
}