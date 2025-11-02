package com.campusya.repository.board.post;

import com.campusya.domain.board.post.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.campusya.domain.board.Board;
import java.util.Optional;
import java.util.List;
import com.campusya.domain.user.User;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    
    // 👇 [수정] 게시글 목록 조회 (삭제/숨김된 글 제외)
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, Pageable pageable);

    // 👇 [수정] 게시판별 최신 글 조회 (삭제/숨김된 글 제외)
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    @Query("SELECT p FROM Post p WHERE (p.title LIKE %:keyword% OR p.content LIKE %:keyword%) AND p.isDeleted = false AND p.isHidden = false")
    List<Post> findByKeyword(@Param("keyword") String keyword);

    // 👇 [추가] 인기글 조회 (좋아요 10개 이상, 숨김/삭제 X, 최신순)
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(int likeCount, Pageable pageable);

    // 👇 [추가] 내가 쓴 글 조회 (삭제/숨김된 글 제외, 최신순)
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}