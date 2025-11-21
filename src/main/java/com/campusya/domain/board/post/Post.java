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

import java.util.ArrayList;
import java.util.List;

/**
 * 게시글 정보를 나타내는 엔티티입니다.
 */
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

    // [수정] @Builder.Default 제거 (생성자 방식 Builder에서는 사용 불가)
    // 대신 필드에서 직접 초기화 (= 0) 하여 JPA 로딩 시 null 방지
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

    // [중요] Builder 패턴 사용 시 초기화 로직
    @Builder
    public Post(Board board, User user, String title, String content, Boolean isAnonymous) {
        this.board = board;
        this.user = user;
        this.title = title;
        this.content = content;
        this.isAnonymous = isAnonymous;
        
        // Builder로 생성 시 null 방지를 위한 명시적 초기화
        this.likeCount = 0;
        this.commentCount = 0;
        this.viewCount = 0;
        this.reportCount = 0;
        this.isHidden = false;
        this.isDeleted = false;
        this.isReported = false;
        this.isEdited = false;
    }

    public void update(PostUpdateRequestDto dto) {
        if (dto.title() != null) {
            this.title = dto.title();
        }
        if (dto.content() != null) {
            this.content = dto.content();
        }
        if (dto.isAnonymous() != null) {
            this.isAnonymous = dto.isAnonymous();
        }
    }
    
    // 컴파일 오류 해결을 위한 Setter
    public void setEdited(boolean isEdited) {
        this.isEdited = isEdited;
    }
    
    public void increaseLikeCount() {
        this.likeCount++;
    }

    public void decreaseLikeCount() {
        if (this.likeCount > 0) {
            this.likeCount--;
        }
    }

    public void markAsReported(int reportThreshold) {
        this.isReported = true;
        this.reportCount++;
        if (this.reportCount >= reportThreshold) {
            this.isHidden = true; 
        }
    }

    public void addImage(PostImage image) {
        this.images.add(image);
    }
}