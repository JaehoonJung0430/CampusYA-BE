package com.campusya.repository.board.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.comment.CommentLike;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page; // 👈 Page 임포트
import org.springframework.data.domain.Pageable; // 👈 Pageable 임포트
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query; // 👈 Query 임포트
import org.springframework.data.repository.query.Param; // 👈 Param 임포트
import org.springframework.stereotype.Repository;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import java.util.Optional;
import java.util.List;

@Repository
public interface CommentLikeRepository extends JpaRepository<CommentLike, Long> {
    Optional<CommentLike> findByCommentAndUser(Comment comment, User user);
  
    @Query("SELECT cl FROM CommentLike cl " +
           "WHERE cl.user = :user " +
           "AND cl.comment.isDeleted = false " +
           "AND cl.comment.isHidden = false " +
           "ORDER BY cl.createdAt DESC")
    Page<CommentLike> findLikedCommentsByUser(@Param("user") User user, Pageable pageable);

    /**
     * [추가] N+1 방지용: 특정 게시글(postId) 내에서 특정 유저(userId)가 좋아요를 누른 '댓글 ID 목록'만 조회
     */
    @Query("SELECT cl.comment.id FROM CommentLike cl " +
           "WHERE cl.user.id = :userId " +
           "AND cl.comment.post.id = :postId")
    List<Long> findLikedCommentIdsByPostAndUser(@Param("postId") Long postId, @Param("userId") Long userId);
}