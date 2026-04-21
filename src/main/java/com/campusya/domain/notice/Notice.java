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

import java.util.ArrayList;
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

    // [Sprint 3] 수정: 다대다(N:M) 관계로 변경
    // departments가 비어있으면(Empty) '학교 전체 공지'로 간주합니다.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "notice_department",
        joinColumns = @JoinColumn(name = "notice_id"),
        inverseJoinColumns = @JoinColumn(name = "department_id")
    )
    private List<Department> departments = new ArrayList<>();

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

    // 청크 방식으로 변경되어 embedding 필드는 제거되었습니다.
    // @Convert(converter = DoubleListToVectorConverter.class)
    // @Column(columnDefinition = "vector(3072)")
    // @ColumnTransformer(write = "?::vector")
    // private List<Double> embedding;

    // public void updateEmbedding(List<Double> embedding) {
    //     this.embedding = embedding;
    // }

    // [Sprint 3] 수정: Builder에 List<Department> 파라미터 추가
    @Builder
    public Notice(Campus campus, List<Department> departments, String title, String category, String content, String summary, String originalUrl, List<Double> embedding) {
        this.campus = campus;
        this.departments = (departments != null) ? departments : new ArrayList<>(); // Null Safety
        this.title = title;
        this.category = category;
        this.summary = summary;
        this.originalUrl = originalUrl;
        // this.embedding = embedding;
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