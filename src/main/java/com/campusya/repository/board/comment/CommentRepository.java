package com.campusya.repository.board.comment;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying; // 👈 추가
import org.springframework.data.jpa.repository.Query; // 👈 추가
import org.springframework.data.repository.query.Param; // 👈 추가
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    
    List<Comment> findAllByPostIdOrderByCreatedAtAsc(Long postId);

    Page<Comment> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);

    // 👇 [신규] Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount + 1 WHERE c.id = :commentId")
    void incrementLikeCount(@Param("commentId") Long commentId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount - 1 WHERE c.id = :commentId AND c.likeCount > 0")
    void decrementLikeCount(@Param("commentId") Long commentId);
}