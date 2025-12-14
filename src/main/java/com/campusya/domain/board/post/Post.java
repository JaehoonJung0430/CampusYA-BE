package com.campusya.domain.board.post;

import com.campusya.domain.board.Board;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.user.User;
import com.campusya.dto.post.PostUpdateRequestDto;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.campusya.config.converter.DoubleListToVectorConverter;
import org.hibernate.annotations.ColumnTransformer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    private Board board;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PostImage> images = new ArrayList<>();

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    @Convert(converter = DoubleListToVectorConverter.class)
    @Column(columnDefinition = "vector(3072)")
    @ColumnTransformer(write = "?::vector") // 👈 추가
    private List<Double> embedding;

    @Column(nullable = false)
    private Integer viewCount = 0;

    @Column(nullable = false)
    private Integer likeCount = 0;

    @Column(nullable = false)
    private Integer commentCount = 0;

    // 👇 [신규] 스크랩 수 (정렬용)
    @Column(nullable = false)
    private Integer scrapCount = 0;

    @Column(nullable = false)
    private Integer reportCount = 0;

    private Boolean isDeleted = false;
    private Boolean isAnonymous = true;
    private Boolean isReported = false;
    private Boolean isHidden = false;
    private Boolean isEdited = false;

    // --- 비즈니스 메서드 ---

    public void increaseCommentCount() {
        this.commentCount++;
    }

    public void decreaseCommentCount() {
        if (this.commentCount > 0) this.commentCount--;
    }
    
    public void increaseLikeCount() {
        this.likeCount++;
    }

    public void decreaseLikeCount() {
        if (this.likeCount > 0) this.likeCount--;
    }

    // 👇 [신규] 스크랩 증감 메서드
    public void increaseScrapCount() {
        this.scrapCount++;
    }

    public void decreaseScrapCount() {
        if (this.scrapCount > 0) this.scrapCount--;
    }

    public void increaseViewCount() {
        this.viewCount++;
    }

    public void setEdited(boolean isEdited) {
        this.isEdited = isEdited;
    }

    public void delete() {
        this.isDeleted = true;
    }

    public void markAsReported(int reportThreshold) {
        this.isReported = true;
        this.reportCount++;
        if (this.reportCount >= reportThreshold) this.isHidden = true; 
    }

    public void addImage(PostImage image) {
        this.images.add(image);
    }

    // [추가] 임베딩 업데이트 편의 메서드
    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
    }

    public void update(String title, String content, Boolean isAnonymous, Map<String, Object> metadata) {
        if (title != null && !title.isBlank()) {
            this.title = title;
        }
        if (content != null && !content.isBlank()) {
            this.content = content;
        }
        if (isAnonymous != null) {
            this.isAnonymous = isAnonymous;
        }
        // 👇 [추가] 메타데이터 업데이트 로직
        if (metadata != null) {
            this.metadata = metadata;
        }
        
        // (수정 여부 플래그가 있다면)
        this.isEdited = true;
    }

    @Builder
    public Post(Board board, User user, String title, String content, Boolean isAnonymous, Map<String, Object> metadata) {
        this.board = board;
        this.user = user;
        this.title = title;
        this.content = content;
        this.isAnonymous = isAnonymous;
        this.metadata = metadata;
        
        // 초기화
        this.viewCount = 0;
        this.likeCount = 0;
        this.commentCount = 0;
        this.scrapCount = 0; // 👈 초기화
        this.reportCount = 0;
        this.isHidden = false;
        this.isDeleted = false;
        this.isReported = false;
        this.isEdited = false;
    }
}