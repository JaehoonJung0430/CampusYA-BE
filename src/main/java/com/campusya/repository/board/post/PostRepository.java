package com.campusya.repository.board.post;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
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
public interface PostRepository extends JpaRepository<Post, Long> {

    // 1. 게시글 목록 조회 (PostService)
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, Pageable pageable);
    
    // 2. '게시판 내 검색'용 (PostService)
    Page<Post> findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, String title, Pageable pageable);

    // 3. 홈 화면용 최신 글 조회 (HomeService) 
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 4. AI 검색용 (AiService)
   @Query(value = "SELECT p.* FROM post p " +
                   "JOIN board b ON p.board_id = b.board_id " +
                   "WHERE (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
                   "@@ to_tsquery('simple', :keyword) " +
                   "AND b.campus_id = :campusId " +
                   "AND p.is_deleted = false AND p.is_hidden = false",
           nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId); // 👈 configName 파라미터 제거

    // 5. 인기글 조회 (PostService)
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(int likeCount, Pageable pageable);

    // 6. 내가 쓴 글 조회 (UserService)
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}