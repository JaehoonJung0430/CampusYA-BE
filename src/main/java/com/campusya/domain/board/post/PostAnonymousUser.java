package com.campusya.domain.board.post;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 게시글(Post)과 사용자(User)를 기준으로 '익명 번호'를 매핑하는 엔티티입니다.
 * (방명록 역할)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(indexes = {
    // 게시글과 사용자로 찾는 쿼리가 매우 빈번하므로, 복합 인덱스(UNIQUE)를 설정합니다.
    @Index(name = "idx_post_user_unique", columnList = "post_id, user_id", unique = true)
})
public class PostAnonymousUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post; // 어느 게시글인지

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user; // 어느 사용자인지

    @Column(nullable = false)
    private Integer anonymousNumber; // 익명 1, 2, 3...

    @Builder
    public PostAnonymousUser(Post post, User user, Integer anonymousNumber) {
        this.post = post;
        this.user = user;
        this.anonymousNumber = anonymousNumber;
    }
}