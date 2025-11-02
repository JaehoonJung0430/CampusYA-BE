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

    // 1. 게시글 목록 조회 (PostService)
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, Pageable pageable);

    // 2. 홈 화면용 최신 글 조회 (HomeService) 
    //    👇 [추가] 이 메소드가 누락되었습니다.
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 3. AI 검색용 (AiService)
    @Query(value = "SELECT * FROM post " +
                   "WHERE (to_tsvector('simple', coalesce(title,'')) || ' ' || to_tsvector('simple', coalesce(content,''))) " +
                   "@@ to_tsquery('simple', :keyword) " + // 👈 'plainto_tsquery'에서 변경
                   "AND is_deleted = false AND is_hidden = false",
           nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword);

    // 4. 인기글 조회 (PostService)
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(int likeCount, Pageable pageable);

    // 5. 내가 쓴 글 조회 (UserService)
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}