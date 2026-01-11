package com.campusya.repository.board.post;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import com.campusya.dto.ai.VectorSearchResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    // 1. 게시판별 조회
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalse(Long boardId, Pageable pageable);
    
    // 2. 게시판 내 검색
    Page<Post> findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalse(Long boardId, String title, Pageable pageable);

    // 3. 캠퍼스 전체 검색
    @Query("SELECT p FROM Post p " +
            "JOIN p.board b " +
            "WHERE b.campus.id IN :campusIds " +
            "AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND p.isDeleted = false " +
            "AND p.isHidden = false")
    Page<Post> searchByCampusIdsAndKeyword(@Param("campusIds") List<Long> campusIds, @Param("keyword") String keyword, Pageable pageable);

    // 4. 캠퍼스 전체 조회
    Page<Post> findAllByBoard_Campus_IdInAndIsDeletedFalseAndIsHiddenFalse(List<Long> campusIds, Pageable pageable);

    // 5. 최신글 조회
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 6. AI 키워드 검색 (Metadata 포함 & 안정성 개선)
    // - title, content, metadata를 모두 텍스트로 합친 후 벡터화하여 검색합니다.
    @Query(value = "SELECT p.* FROM post p " +
            "JOIN board b ON p.board_id = b.board_id " +
            "WHERE to_tsvector('simple', coalesce(p.title,'') || ' ' || coalesce(p.content,'') || ' ' || coalesce(cast(p.metadata as text),'')) " +
            "@@ to_tsquery('simple', :keyword) " +
            "AND b.campus_id IN (:campusIds) " +
            "AND p.is_deleted = false AND p.is_hidden = false " +
            "LIMIT 10", 
            nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // 7. AI 벡터 검색 (수정됨)
    @Query(value = "SELECT p.post_id AS id, (p.embedding <-> cast(:embedding as vector)) AS distance " +
            "FROM post p " +
            "JOIN board b ON p.board_id = b.board_id " +
            "WHERE b.campus_id IN (:campusIds) " +
            "AND p.embedding IS NOT NULL " +
            "AND p.is_deleted = false AND p.is_hidden = false " +
            "ORDER BY distance ASC " +
            "LIMIT 20", // LIMIT 확장
            nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusIds") List<Long> campusIds);

    // 8. 인기글 조회
    // 🔴 [수정] 이름 뒤에 붙어있던 OrderByCreatedAtDesc 제거 -> Pageable 정렬 적용됨
    Page<Post> findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalse(int likeCount, Pageable pageable);

    // 9. 내가 쓴 글 조회
    Page<Post> findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(User user, Pageable pageable);

    // Atomic Updates
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Post p SET p.viewCount = p.viewCount + 1 WHERE p.id = :postId")
    void incrementViewCount(@Param("postId") Long postId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Post p SET p.likeCount = p.likeCount + 1 WHERE p.id = :postId")
    void incrementLikeCount(@Param("postId") Long postId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Post p SET p.likeCount = p.likeCount - 1 WHERE p.id = :postId AND p.likeCount > 0")
    void decrementLikeCount(@Param("postId") Long postId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Post p SET p.scrapCount = p.scrapCount + 1 WHERE p.id = :postId")
    void incrementScrapCount(@Param("postId") Long postId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Post p SET p.scrapCount = p.scrapCount - 1 WHERE p.id = :postId AND p.scrapCount > 0")
    void decrementScrapCount(@Param("postId") Long postId);

    @Query(value = """
        SELECT p.* FROM post p
        INNER JOIN (
            SELECT post_id, 
                   ROW_NUMBER() OVER (PARTITION BY board_id ORDER BY created_at DESC) as rn
            FROM post
            WHERE board_id IN (:boardIds)
              AND is_deleted = false 
              AND is_hidden = false
        ) ranked ON p.post_id = ranked.post_id
        WHERE ranked.rn = 1
    """, nativeQuery = true)
    List<Post> findLatestPostsByBoardIds(@Param("boardIds") List<Long> boardIds);
}