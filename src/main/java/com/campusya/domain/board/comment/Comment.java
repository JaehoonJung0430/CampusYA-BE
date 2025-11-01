package com.campusya.domain.board.comment;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.campusya.dto.comment.CommentUpdateRequestDto;

import java.util.ArrayList;
import java.util.List;

/**
 * 댓글 정보를 나타내는 엔티티입니다. 대댓글 기능을 위해 자기 자신을 참조하는 관계를 가집니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "comment_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 대댓글 기능을 위한 부모 댓글 참조. 최상위 댓글은 null.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_comment_id")
    private Comment parent;

    // 부모 댓글 입장에서 가질 자식 댓글 목록
    @OneToMany(mappedBy = "parent", orphanRemoval = true)
    private List<Comment> children = new ArrayList<>();

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    private Integer likeCount = 0;
    private Boolean isDeleted = false;
    private Boolean isAnonymous = true;
    private Boolean isEdited = false;
    private Boolean isReported = false;
    private Boolean isHidden = false;
    private Integer reportCount = 0;

    @Builder
    public Comment(Post post, User user, Comment parent, String content, boolean isAnonymous) {
        this.post = post;
        this.user = user;
        this.parent = parent;
        this.content = content;
        this.isAnonymous = isAnonymous;
    }

    public void update(CommentUpdateRequestDto dto) {
        if (dto.content() != null) {
            this.content = dto.content();
        }
        if (dto.isAnonymous() != null) {
            this.isAnonymous = dto.isAnonymous();
        }
        this.isEdited = true; // 수정되었음을 표시
    }

    public void delete() {
        this.isDeleted = true;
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
}