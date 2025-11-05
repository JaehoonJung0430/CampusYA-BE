package com.campusya.domain.board.post;

import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 게시글에 첨부된 이미지를 저장하는 엔티티입니다. (Post와 1:N 관계)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostImage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_image_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post; // 이 이미지가 속한 게시글

    @Column(nullable = false, length = 1000)
    private String imageUrl; // S3에 업로드된 이미지의 전체 URL

    @Column(nullable = false)
    private Integer imageOrder; // 이미지 순서 (0번째, 1번째...)

    @Builder
    public PostImage(Post post, String imageUrl, Integer imageOrder) {
        this.post = post;
        this.imageUrl = imageUrl;
        this.imageOrder = imageOrder;
    }
}