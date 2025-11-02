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

@Repository
public interface CommentLikeRepository extends JpaRepository<CommentLike, Long> {
    Optional<CommentLike> findByCommentAndUser(Comment comment, User user);
  
    @Query("SELECT cl FROM CommentLike cl " +
           "WHERE cl.user = :user " +
           "AND cl.comment.isDeleted = false " +
           "AND cl.comment.isHidden = false " +
           "ORDER BY cl.createdAt DESC")
    Page<CommentLike> findLikedCommentsByUser(@Param("user") User user, Pageable pageable);
}