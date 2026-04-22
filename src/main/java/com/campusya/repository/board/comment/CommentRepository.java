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
    
    // 👇 [수정됨] N+1 방지를 위해 Fetch Join 적용
    // 댓글 조회 시 작성자(User) 정보를 한 번의 쿼리로 모두 가져옵니다.
    // parent를 Fetch Join 하지 않는 이유는, 트리 조립 로직(Java) 안에서 Map으로 O(1) 탐색을 하므로
    // 불필요한 JOIN 카테시안 곱(Cartesian Product) 확장을 막기 위함입니다.
    @Query("SELECT c FROM Comment c " +
           "JOIN FETCH c.user u " +
           "WHERE c.post.id = :postId " +
           "ORDER BY c.createdAt ASC")
    List<Comment> findAllByPostIdOrderByCreatedAtAsc(@Param("postId") Long postId);

    // 내 댓글 목록 조회 시에도 게시글(Post), 게시판(Board), 작성자(User) Fetch Join
    @Query("SELECT c FROM Comment c " +
           "JOIN FETCH c.post p " +
           "JOIN FETCH p.board b " +
           "JOIN FETCH c.user u " +
           "WHERE c.user = :user AND c.isDeleted = false AND c.isHidden = false " +
           "ORDER BY c.createdAt DESC")
    Page<Comment> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(@Param("user") User user, Pageable pageable);

    // 👇 [신규] Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount + 1 WHERE c.id = :commentId")
    void incrementLikeCount(@Param("commentId") Long commentId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount - 1 WHERE c.id = :commentId AND c.likeCount > 0")
    void decrementLikeCount(@Param("commentId") Long commentId);
}