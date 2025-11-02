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

    // 👇 [추가] '게시판 내 검색'용 (제목으로 검색, 최신순)
    Page<Post> findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Long boardId, String title, Pageable pageable);

    // 2. 홈 화면용 최신 글 조회 (HomeService) 
    //    👇 [추가] 이 메소드가 누락되었습니다.
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 3. AI 검색용 (AiService)
    @Query(value = "SELECT p.* FROM post p " +
                   "JOIN board b ON p.board_id = b.board_id " + // 👈 board 테이블과 JOIN
                   "WHERE (to_tsvector('simple', coalesce(p.title,'')) || ' ' || to_tsvector('simple', coalesce(p.content,''))) " +
                   "@@ plainto_tsquery('simple', :keyword) " +
                   "AND b.campus_id = :campusId " + // 👈 [추가] 캠퍼스 ID로 필터링
                   "AND p.is_deleted = false AND p.is_hidden = false",
           nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusId") Long campusId); // 👈 campusId 파라미터 추가

    // 4. 인기글 조회 (PostService)
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(int likeCount, Pageable pageable);

    // 5. 내가 쓴 글 조회 (UserService)
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);
}