package com.campusya.domain.petition;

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

    /**
     * 청원 생성 당시의 캠퍼스 정책 목표 서명 수 (스냅샷).
     * 생성 이후 캠퍼스의 정책이 변경되더라도, 과거 청원의 달성 기준과 달성률 퍼센티지가
     * 왜곡되지 않도록 엔티티 내부에 고정 보관합니다. (하드코딩 제거)
     */
    @Column(nullable = false)
    private Integer signatureGoal;

    @Column(nullable = false)
    private LocalDateTime startDate;

    @Column(nullable = false)
    private LocalDateTime endDate;

    // --- [기존] 답변 내용 ---
    @Column(columnDefinition = "TEXT")
    private String answerContent;

    // --- [추가] 답변 상세 정보 (책임 소재 및 이력 관리) ---
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "answerer_id")
    private User answerer; // 답변을 작성한 관리자/학생회 계정

    private LocalDateTime answeredAt; // 최초 답변 일시

    private LocalDateTime answerUpdatedAt; // 답변 수정 일시
    // ------------------------------------------------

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

    @OneToMany(mappedBy = "petition", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PetitionImage> images = new ArrayList<>();

    @Column(name = "author_student_id_image_url")
    private String authorStudentIdImageUrl;

    @Builder
    public Petition(Campus campus, User user, String title, String content, PetitionCategory category, 
                    LocalDateTime startDate, LocalDateTime endDate, Integer signatureGoal, String authorStudentIdImageUrl) {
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
        this.signatureGoal = signatureGoal; // 동적으로 주입받음
        this.isReported = false;
        this.reportCount = 0;
        this.isHidden = false;
        this.authorStudentIdImageUrl = authorStudentIdImageUrl;
    }
    
    // 상태 변경 메서드 (Service/Scheduler에서 호출)
    public void updateStatus(PetitionStatus status) {
        this.status = status;
    }

    // 단순 답변 등록 -> 기능을 확장하여 registerAnswer로 대체
    public void registerAnswer(String answerContent, User answerer) {
        this.answerContent = answerContent;
        this.answerer = answerer;
        this.status = PetitionStatus.ANSWERED;
        this.answeredAt = LocalDateTime.now();
    }

    // 답변 수정
    public void updateAnswer(String answerContent, User modifier) {
        this.answerContent = answerContent;
        // 수정자(modifier) 정보는 로그로 남기거나 필요시 별도 필드(lastModifier)에 저장
        this.answerUpdatedAt = LocalDateTime.now();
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
}