package com.campusya.repository.board.post;

import com.campusya.domain.board.post.PostLike;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import java.util.Optional;
import java.util.List;

@Repository
public interface PostLikeRepository extends JpaRepository<PostLike, Long> {
    Optional<PostLike> findByPostAndUser(Post post, User user);

    // 👈 [추가] 게시글 상세 조회 시, 좋아요 여부만 빠르게 확인
    boolean existsByPostAndUser(Post post, User user);

    @Query("SELECT pl FROM PostLike pl " +
           "WHERE pl.user = :user " +
           "AND pl.post.isDeleted = false " +
           "AND pl.post.isHidden = false " +
           "ORDER BY pl.createdAt DESC")
    Page<PostLike> findLikedPostsByUser(@Param("user") User user, Pageable pageable);

    @Query("SELECT pl.post.id FROM PostLike pl WHERE pl.user = :user")
    List<Long> findLikedPostIdsByUser(@Param("user") User user);
}