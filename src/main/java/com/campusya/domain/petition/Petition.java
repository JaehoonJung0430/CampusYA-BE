package com.campusya.domain.petition;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.PetitionCategory; // 👈 변경
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.school.Campus;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import com.campusya.config.converter.DoubleListToVectorConverter;
import org.hibernate.annotations.ColumnTransformer;

import java.time.LocalDateTime;
import java.util.ArrayList; // 👈 추가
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

    // 👇 [수정] String -> Enum 변경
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
    @ColumnTransformer(write = "?::vector") // 👈 핵심: DB에 넣을 때 강제 형변환
    private List<Double> embedding;

    // [추가] 생성자 혹은 빌더에 embedding 필드 추가 필요 (또는 아래 메서드 사용)
    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
    }
    
    // 👇 [추가] 이미지 리스트 매핑
    @OneToMany(mappedBy = "petition", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PetitionImage> images = new ArrayList<>();

    

    @Builder
    public Petition(Campus campus, User user, String title, String content, PetitionCategory category, LocalDateTime startDate, LocalDateTime endDate) {
        this.campus = campus;
        this.user = user;
        this.title = title;
        this.content = content;
        this.category = category; // 👈 Enum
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

    public void addSignature() {
        this.signatureCount++;
        if (this.signatureCount >= this.signatureGoal && this.status == PetitionStatus.ONGOING) {
            this.status = PetitionStatus.WAITING;
        }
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
        this.viewCount++;
    }
}