// src/main/java/com/campusya/domain/board/post/Post.java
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

    // 동적 메타데이터 (JSONB)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    // AI 검색용 벡터
    @Column(columnDefinition = "vector(768)")
    private List<Double> embedding;

    // 👇 [수정] @Builder.Default 제거하고 필드에서 직접 초기화 (= 0)
    @Column(nullable = false)
    private Integer viewCount = 0;

    @Column(nullable = false)
    private Integer likeCount = 0;

    @Column(nullable = false)
    private Integer commentCount = 0;

    @Column(nullable = false)
    private Integer reportCount = 0;

    private Boolean isDeleted = false;
    private Boolean isAnonymous = true;
    private Boolean isReported = false;
    private Boolean isHidden = false;
    private Boolean isEdited = false;

    public void increaseCommentCount() {
        this.commentCount++;
    }

    public void decreaseCommentCount() {
        if (this.commentCount > 0) {
            this.commentCount--;
        }
    }

    public void delete() {
        this.isDeleted = true;
    }

    @Builder
    public Post(Board board, User user, String title, String content, Boolean isAnonymous, Map<String, Object> metadata) {
        this.board = board;
        this.user = user;
        this.title = title;
        this.content = content;
        this.isAnonymous = isAnonymous;
        this.metadata = metadata;
        
        // 👇 [수정] 생성자 내부에서 명시적으로 초기화 (가장 안전함)
        this.viewCount = 0;
        this.likeCount = 0;
        this.commentCount = 0;
        this.reportCount = 0;
        this.isHidden = false;
        this.isDeleted = false;
        this.isReported = false;
        this.isEdited = false;
    }

    public void update(PostUpdateRequestDto dto) {
        if (dto.title() != null) this.title = dto.title();
        if (dto.content() != null) this.content = dto.content();
        if (dto.isAnonymous() != null) this.isAnonymous = dto.isAnonymous();
    }
    
    public void setEdited(boolean isEdited) {
        this.isEdited = isEdited;
    }
    
    public void increaseLikeCount() {
        this.likeCount++;
    }

    public void decreaseLikeCount() {
        if (this.likeCount > 0) this.likeCount--;
    }

    public void markAsReported(int reportThreshold) {
        this.isReported = true;
        this.reportCount++;
        if (this.reportCount >= reportThreshold) this.isHidden = true; 
    }

    public void addImage(PostImage image) {
        this.images.add(image);
    }
}