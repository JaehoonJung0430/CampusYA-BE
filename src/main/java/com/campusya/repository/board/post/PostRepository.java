// src/main/java/com/campusya/repository/board/post/PostRepository.java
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

    // 1. 특정 게시판 전체 조회
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, Pageable pageable);
    
    // 2. 특정 게시판 내 검색
    Page<Post> findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, String title, Pageable pageable);

    // 3. 내 캠퍼스 내 통합 검색 (제목 OR 내용)
    @Query("SELECT p FROM Post p " +
           "JOIN p.board b " +
           "WHERE b.campus.id = :campusId " +
           "AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND p.isDeleted = false " +
           "AND p.isHidden = false " +
           "ORDER BY p.createdAt DESC")
    Page<Post> searchByCampusAndKeyword(@Param("campusId") Long campusId, @Param("keyword") String keyword, Pageable pageable);

    // 4. 내 캠퍼스 전체 글 조회
    Page<Post> findAllByBoard_Campus_IdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long campusId, Pageable pageable);

    // 5. 홈 화면용 최신 글 조회
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 6. AI 검색용 (Native Query) - [확인] campus_id 조건이 이미 포함되어 있음
    @Query(value = "SELECT p.* FROM post p " +
            "JOIN board b ON p.board_id = b.board_id " +
            "WHERE (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND b.campus_id = :campusId " + // 👈 여기! AI도 본인 캠퍼스만 검색함
            "AND p.is_deleted = false AND p.is_hidden = false",
            nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId);

    // 7. [수정] 인기글 조회 (본인 캠퍼스 한정)
    @Query("SELECT p FROM Post p " +
           "JOIN p.board b " +
           "WHERE b.campus.id = :campusId " + // 👈 캠퍼스 조건 추가
           "AND p.likeCount >= :likeCount " +
           "AND p.isDeleted = false " +
           "AND p.isHidden = false " +
           "ORDER BY p.createdAt DESC")
    Page<Post> findHotPostsByCampus(@Param("campusId") Long campusId, @Param("likeCount") int likeCount, Pageable pageable);

    // 8. 내가 쓴 글 조회
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}