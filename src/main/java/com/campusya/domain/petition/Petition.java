package com.campusya.domain.petition;

import com.campusya.config.converter.DoubleListToVectorConverter;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.school.Campus;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.ColumnTransformer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Petition extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "petition_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PetitionCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PetitionStatus status;

    @Column(nullable = false)
    @ColumnDefault("0")
    private Integer signatureCount = 0;

    @Column(nullable = false)
    private Integer signatureGoal = 100;

    @Column(nullable = false)
    private LocalDateTime startDate;

    @Column(nullable = false)
    private LocalDateTime endDate;

    @Column(columnDefinition = "TEXT")
    private String answerContent;

    @Column(nullable = false)
    @ColumnDefault("0")
    private Integer viewCount = 0;
    
    @Column(nullable = false)
    @ColumnDefault("false")
    private Boolean isReported = false;

    @Column(nullable = false)
    @ColumnDefault("0")
    private Integer reportCount = 0;

    @Column(nullable = false)
    @ColumnDefault("false")
    private Boolean isHidden = false;

    @Convert(converter = DoubleListToVectorConverter.class)
    @Column(columnDefinition = "vector(3072)")
    @ColumnTransformer(write = "?::vector")
    private List<Double> embedding;

    @OneToMany(mappedBy = "petition", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PetitionImage> images = new ArrayList<>();

    @Builder
    public Petition(Campus campus, User user, String title, String content, PetitionCategory category, LocalDateTime startDate, LocalDateTime endDate) {
        this.campus = campus;
        this.user = user;
        this.title = title;
        this.content = content;
        this.category = category;
        this.status = PetitionStatus.ONGOING;
        this.startDate = startDate;
        this.endDate = endDate;
        this.signatureCount = 0;
        this.viewCount = 0;
        this.signatureGoal = 100;
        this.isReported = false;
        this.reportCount = 0;
        this.isHidden = false;
    }

    // [수정] 서명이 추가되어도 상태를 바꾸지 않음 (단순 카운팅만 - 실제 카운팅은 DB 쿼리로 함)
    public void addSignature() {
        // ❌ 삭제: if (signatureCount >= goal) status = WAITING; 
        // 이제 아무것도 하지 않음 (상태 변경은 스케줄러에게 위임)
    }
    
    // 👇 [신규] 상태 변경 메서드 추가 (Service에서 호출)
    public void updateStatus(PetitionStatus status) {
        this.status = status;
    }

    public void answer(String answerContent) {
        this.answerContent = answerContent;
        this.status = PetitionStatus.ANSWERED;
    }
    
    public void expire() {
        this.status = PetitionStatus.EXPIRED;
    }

    public void markAsReported(int reportThreshold) {
        this.isReported = true;
        this.reportCount++;
        if (this.reportCount >= reportThreshold) {
            this.isHidden = true; 
        }
    }

    public void increaseViewCount() {
        // 더 이상 Java 객체에서 숫자를 올리지 않음 (DB에서 처리)
        // this.viewCount++;
    }

    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
    }
}