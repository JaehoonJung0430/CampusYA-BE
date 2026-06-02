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
import com.campusya.dto.board.PostListResponseDto;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    // 1. 게시판별 전체 조회 (최적화)
    // 👇 [수정됨] SELECT new를 통해 DTO로 바로 받으며, User, Board를 JOIN하여 N+1 방지. 서브쿼리로 첫 번째 이미지 URL 획득.
    @Query("SELECT new com.campusya.dto.board.PostListResponseDto(" +
           "p.id, b.id, b.name, p.title, p.content, u.nickname, u.profileImageUrl, p.isAnonymous, " +
           "p.likeCount, p.commentCount, p.scrapCount, p.createdAt, " +
           "(SELECT pi.imageUrl FROM PostImage pi WHERE pi.post = p ORDER BY pi.imageOrder ASC LIMIT 1)) " +
           "FROM Post p " +
           "JOIN p.board b " +
           "JOIN p.user u " +
           "WHERE p.board.id = :boardId AND p.isDeleted = false AND p.isHidden = false")
    Page<PostListResponseDto> findDtoAllByBoardId(@Param("boardId") Long boardId, Pageable pageable);

    // [통합 검색 1] (유저 검색용 - websearch_to_tsquery 유지)
    @Query(value = """
            SELECT p.* FROM post p
            WHERE p.board_id = :boardId
            AND p.is_deleted = false
            AND p.is_hidden = false
            AND (
                to_tsvector('simple', 
                    COALESCE(p.title, '') || ' ' || 
                    COALESCE(p.content, '') || ' ' || 
                    COALESCE(CAST(p.metadata AS TEXT), '')
                ) @@ websearch_to_tsquery('simple', :keyword)
            )
            """,
            countQuery = """
            SELECT count(*) FROM post p
            WHERE p.board_id = :boardId
            AND p.is_deleted = false
            AND p.is_hidden = false
            AND (
                to_tsvector('simple', 
                    COALESCE(p.title, '') || ' ' || 
                    COALESCE(p.content, '') || ' ' || 
                    COALESCE(CAST(p.metadata AS TEXT), '')
                ) @@ websearch_to_tsquery('simple', :keyword)
            )
            """,
            nativeQuery = true)
    Page<Post> searchByBoardIdAndKeyword(@Param("boardId") Long boardId, @Param("keyword") String keyword, Pageable pageable);


    // [통합 검색 2] (유저 검색용 - websearch_to_tsquery 유지)
    @Query(value = """
            SELECT p.* FROM post p
            JOIN board b ON p.board_id = b.board_id
            WHERE b.campus_id IN (:campusIds)
            AND p.is_deleted = false
            AND p.is_hidden = false
            AND (
                to_tsvector('simple', 
                    COALESCE(p.title, '') || ' ' || 
                    COALESCE(p.content, '') || ' ' || 
                    COALESCE(CAST(p.metadata AS TEXT), '')
                ) @@ websearch_to_tsquery('simple', :keyword)
            )
            """,
            countQuery = """
            SELECT count(*) FROM post p
            JOIN board b ON p.board_id = b.board_id
            WHERE b.campus_id IN (:campusIds)
            AND p.is_deleted = false
            AND p.is_hidden = false
            AND (
                to_tsvector('simple', 
                    COALESCE(p.title, '') || ' ' || 
                    COALESCE(p.content, '') || ' ' || 
                    COALESCE(CAST(p.metadata AS TEXT), '')
                ) @@ websearch_to_tsquery('simple', :keyword)
            )
            """,
            nativeQuery = true)
    Page<Post> searchByCampusIdsAndKeyword(@Param("campusIds") List<Long> campusIds, @Param("keyword") String keyword, Pageable pageable);

    // 4. 캠퍼스 전체 조회
    @Query("SELECT new com.campusya.dto.board.PostListResponseDto(" +
           "p.id, b.id, b.name, p.title, p.content, u.nickname, u.profileImageUrl, p.isAnonymous, " +
           "p.likeCount, p.commentCount, p.scrapCount, p.createdAt, " +
           "(SELECT pi.imageUrl FROM PostImage pi WHERE pi.post = p ORDER BY pi.imageOrder ASC LIMIT 1)) " +
           "FROM Post p " +
           "JOIN p.board b " +
           "JOIN p.user u " +
           "WHERE b.campus.id IN :campusIds AND p.isDeleted = false AND p.isHidden = false")
    Page<PostListResponseDto> findDtoAllByCampusIds(@Param("campusIds") List<Long> campusIds, Pageable pageable);

    // 5. 최신글 조회
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 6. AI 키워드 검색 (수정됨: websearch_to_tsquery -> to_tsquery)
    @Query(value = """
            SELECT p.* FROM post p 
            JOIN board b ON p.board_id = b.board_id 
            WHERE to_tsvector('simple', coalesce(p.title,'') || ' ' || coalesce(p.content,'') || ' ' || coalesce(cast(p.metadata as text),'')) 
            @@ to_tsquery('simple', :keyword) 
            AND b.campus_id IN (:campusIds) 
            AND p.is_deleted = false AND p.is_hidden = false 
            LIMIT 10
            """, 
            nativeQuery = true)
    List<Post> findByKeywordFTS(@Param("keyword") String keyword, @Param("campusIds") List<Long> campusIds);

    // 7. AI 벡터 검색
    @Query(value = """
            SELECT p.post_id AS id, (p.embedding <-> cast(:embedding as vector)) AS distance 
            FROM post p 
            JOIN board b ON p.board_id = b.board_id 
            WHERE b.campus_id IN (:campusIds) 
            AND p.embedding IS NOT NULL 
            AND p.is_deleted = false AND p.is_hidden = false 
            ORDER BY distance ASC 
            LIMIT 20
            """,
            nativeQuery = true)
    List<VectorSearchResult> findByVectorSimilarity(@Param("embedding") String embedding, @Param("campusIds") List<Long> campusIds);

    // 8. 인기글 조회
    @Query("SELECT new com.campusya.dto.board.PostListResponseDto(" +
           "p.id, b.id, b.name, p.title, p.content, u.nickname, u.profileImageUrl, p.isAnonymous, " +
           "p.likeCount, p.commentCount, p.scrapCount, p.createdAt, " +
           "(SELECT pi.imageUrl FROM PostImage pi WHERE pi.post = p ORDER BY pi.imageOrder ASC LIMIT 1)) " +
           "FROM Post p " +
           "JOIN p.board b " +
           "JOIN p.user u " +
           "WHERE p.likeCount >= :minLikeCount AND p.isDeleted = false AND p.isHidden = false")
    Page<PostListResponseDto> findDtoHotPosts(@Param("minLikeCount") int minLikeCount, Pageable pageable);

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

    // 👇 [추가해야 할 검색 쿼리 1] 통합 검색 (게시판별)
    @Query("SELECT new com.campusya.dto.board.PostListResponseDto(" +
           "p.id, b.id, b.name, p.title, p.content, u.nickname, u.profileImageUrl, p.isAnonymous, " +
           "p.likeCount, p.commentCount, p.scrapCount, p.createdAt, " +
           "(SELECT pi.imageUrl FROM PostImage pi WHERE pi.post = p ORDER BY pi.imageOrder ASC LIMIT 1)) " +
           "FROM Post p " +
           "JOIN p.board b " +
           "JOIN p.user u " +
           "WHERE p.board.id = :boardId AND p.isDeleted = false AND p.isHidden = false " +
           "AND (p.title LIKE %:keyword% OR p.content LIKE %:keyword%)")
    Page<PostListResponseDto> searchDtoByBoardIdAndKeyword(@Param("boardId") Long boardId, @Param("keyword") String keyword, Pageable pageable);

    // 👇 [추가해야 할 검색 쿼리 2] 통합 검색 (캠퍼스 전체)
    @Query("SELECT new com.campusya.dto.board.PostListResponseDto(" +
           "p.id, b.id, b.name, p.title, p.content, u.nickname, u.profileImageUrl, p.isAnonymous, " +
           "p.likeCount, p.commentCount, p.scrapCount, p.createdAt, " +
           "(SELECT pi.imageUrl FROM PostImage pi WHERE pi.post = p ORDER BY pi.imageOrder ASC LIMIT 1)) " +
           "FROM Post p " +
           "JOIN p.board b " +
           "JOIN p.user u " +
           "WHERE b.campus.id IN :campusIds AND p.isDeleted = false AND p.isHidden = false " +
           "AND (p.title LIKE %:keyword% OR p.content LIKE %:keyword%)")
    Page<PostListResponseDto> searchDtoByCampusIdsAndKeyword(@Param("campusIds") List<Long> campusIds, @Param("keyword") String keyword, Pageable pageable);

    // 리랭커에서 N+1 문제를 방지하기 위한 Fetch Join 쿼리
    @Query("SELECT DISTINCT p FROM Post p LEFT JOIN FETCH p.board WHERE p.id IN :ids")
    List<Post> findAllByIdWithBoard(@Param("ids") List<Long> ids);
}