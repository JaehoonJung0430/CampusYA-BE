package com.campusya.repository.board.post;

import com.campusya.domain.board.post.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    // 특정 게시판(boardId)의 글 목록을 페이지네이션하여 최신순으로 조회
    Page<Post> findAllByBoardIdOrderByCreatedAtDesc(Long boardId, Pageable pageable);
}