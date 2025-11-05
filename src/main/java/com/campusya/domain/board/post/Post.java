package com.campusya.domain.board.post;

import com.campusya.domain.board.Board;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.campusya.dto.post.PostUpdateRequestDto;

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

    private Integer viewCount = 0;
    private Integer likeCount = 0;
    private Integer commentCount = 0;
    private Boolean isDeleted = false; // 논리적 삭제 여부
    private Boolean isAnonymous = true; // 익명 여부
    private Boolean isReported = false;
    private Boolean isHidden = false;
    private Integer reportCount = 0;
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
    public Post(Board board, User user, String title, String content, Boolean isAnonymous) {
        this.board = board;
        this.user = user;
        this.title = title;
        this.content = content;
        this.isAnonymous = isAnonymous;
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
        this.isEdited = true; // 수정되었음을 표시
    }
    
    public void increaseLikeCount() {
        this.likeCount++;
    }

    public void decreaseLikeCount() {
        if (this.likeCount > 0) {
            this.likeCount--;
        }
    }

    public void markAsReported(int reportThreshold) { // 👈 파라미터 추가
        this.isReported = true;
        this.reportCount++;
        if (this.reportCount >= reportThreshold) { // 👈 임계값 체크
            this.isHidden = true; // 👈 숨김 처리
        }
    }

    public void addImage(PostImage image) {
        this.images.add(image);
    }
}