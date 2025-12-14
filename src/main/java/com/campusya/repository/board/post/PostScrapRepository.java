package com.campusya.repository.board.post;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostScrap;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostScrapRepository extends JpaRepository<PostScrap, Long> {
    
    Optional<PostScrap> findByPostAndUser(Post post, User user);
    
    boolean existsByPostAndUser(Post post, User user);

    // [복구] 내가 스크랩한 글 목록 조회 (Page<Post> 반환)
    @Query("SELECT ps.post FROM PostScrap ps WHERE ps.user = :user ORDER BY ps.createdAt DESC")
    Page<Post> findScrappedPostsByUser(@Param("user") User user, Pageable pageable);

    // [최적화용] 특정 유저가 스크랩한 게시글 ID 목록만 조회
    @Query("SELECT ps.post.id FROM PostScrap ps WHERE ps.user = :user")
    List<Long> findScrappedPostIdsByUser(@Param("user") User user);
}