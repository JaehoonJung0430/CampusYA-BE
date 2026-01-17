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

    // 1. 게시판별 전체 조회 (검색어 없음)
    Page<Post> findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalse(Long boardId, Pageable pageable);

    /**
     * [통합 검색 1] 특정 게시판 내 검색 (제목 + 내용 + 메타데이터)
     * - PostgreSQL FTS(websearch_to_tsquery) 사용
     * - '상수역 맛집' 검색 시 -> Metadata에 '상수역'이 있고 Title에 '맛집'이 있어도 검색됨 (Cross-Field Match)
     */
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


    /**
     * [통합 검색 2] 캠퍼스 전체 검색 (제목 + 내용 + 메타데이터)
     * - 기존 JPQL을 Native Query로 변경하여 JSONB 검색 지원
     */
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

    // 4. 캠퍼스 전체 조회 (검색어 없음)
    Page<Post> findAllByBoard_Campus_IdInAndIsDeletedFalseAndIsHiddenFalse(List<Long> campusIds, Pageable pageable);

    // 5. 최신글 조회
    Optional<Post> findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(Board board);

    // 6. AI 키워드 검색 (Metadata 포함 & 안정성 개선) - AI 서비스용 리스트 반환
    @Query(value = """
            SELECT p.* FROM post p 
            JOIN board b ON p.board_id = b.board_id 
            WHERE to_tsvector('simple', coalesce(p.title,'') || ' ' || coalesce(p.content,'') || ' ' || coalesce(cast(p.metadata as text),'')) 
            @@ websearch_to_tsquery('simple', :keyword) 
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