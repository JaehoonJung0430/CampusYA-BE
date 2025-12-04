package com.campusya.domain.notice;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import com.campusya.config.converter.DoubleListToVectorConverter;
import org.hibernate.annotations.ColumnTransformer;
import io.hypersistence.utils.hibernate.type.json.JsonType;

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

    // 👇 [수정] 좋아요 -> 스크랩 수
    @Column(nullable = false)
    @ColumnDefault("0")
    private Integer scrapCount = 0;

    @Convert(converter = DoubleListToVectorConverter.class)
    @Column(columnDefinition = "vector(3072)")
    @ColumnTransformer(write = "?::vector") // 👈 추가
    private List<Double> embedding;

    // [추가] 임베딩 업데이트 편의 메서드
    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
    }

    @Builder
    public Notice(Campus campus, String title, String category, String content, String summary, String originalUrl, List<Double> embedding) {
        this.campus = campus;
        this.title = title;
        this.category = category;
        this.summary = summary;
        this.originalUrl = originalUrl;
        this.embedding = embedding;
        this.content = content;
        this.viewCount = 0L;
        this.scrapCount = 0; // 초기화
    }

    public void increaseViewCount() {
        this.viewCount++;
    }

    // 👇 [수정] 스크랩 메서드
    public void increaseScrapCount() {
        this.scrapCount++;
    }

    public void decreaseScrapCount() {
        if (this.scrapCount > 0) {
            this.scrapCount--;
        }
    }
}