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

    // 1. [수정] 이름에서 'OrderByCreatedAtDesc' 제거 -> Pageable 정렬 사용
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalse(Long boardId, Pageable pageable);
    
    // 2. [수정] 이름에서 'OrderByCreatedAtDesc' 제거
    Page<Post> findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalse(Long boardId, String title, Pageable pageable);

    // 3. [수정] 쿼리에서 'ORDER BY' 제거
    @Query("SELECT p FROM Post p " +
           "JOIN p.board b " +
           "WHERE b.campus.id = :campusId " +
           "AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND p.isDeleted = false " +
           "AND p.isHidden = false") // 👈 ORDER BY 제거됨
    Page<Post> searchByCampusAndKeyword(@Param("campusId") Long campusId, @Param("keyword") String keyword, Pageable pageable);

    // 4. [수정] 이름에서 'OrderByCreatedAtDesc' 제거
    Page<Post> findAllByBoard_Campus_IdAndIsDeletedFalseAndIsHiddenFalse(Long campusId, Pageable pageable);

    // 5. (HomeService용 - 단건 조회라 정렬 조건 유지)
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 6. AI 검색용 (Native Query - 유지)
    @Query(value = "SELECT p.* FROM post p " +
            "JOIN board b ON p.board_id = b.board_id " +
            "WHERE (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND b.campus_id = :campusId " +
            "AND p.is_deleted = false AND p.is_hidden = false",
            nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 7. 인기글 조회 (정렬 조건 유지 - 인기글 기준이므로)
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(int likeCount, Pageable pageable);

    // 8. 내가 쓴 글 조회 (정렬 조건 유지 - 내 활동은 항상 최신순)
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}