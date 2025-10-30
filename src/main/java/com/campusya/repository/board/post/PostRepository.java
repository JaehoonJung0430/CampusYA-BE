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

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    // 특정 게시판(boardId)의 글 목록을 페이지네이션하여 최신순으로 조회
    Page<Post> findAllByBoardIdOrderByCreatedAtDesc(Long boardId, Pageable pageable);
     @Query("SELECT p FROM Post p WHERE p.title LIKE %:keyword% OR p.content LIKE %:keyword%")
    List<Post> findByKeyword(@Param("keyword") String keyword);

    Optional<Post> findTopByBoardOrderByCreatedAtDesc(Board board);
}