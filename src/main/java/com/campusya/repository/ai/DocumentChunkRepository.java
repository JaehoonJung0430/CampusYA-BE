package com.campusya.repository.ai;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.ChunkSearchResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<com.campusya.domain.ai.AiChatRoom, Long> {

    @Modifying
    @Query(value = """
            INSERT INTO document_chunk (source_type, source_id, campus_id, chunk_index, content, embedding) 
            VALUES (:#{#type.name()}, :sourceId, :campusId, :idx, :content, CAST(:embeddingStr AS vector))
            """, nativeQuery = true)
    void insertChunk(@Param("type") AiSourceType type,
                     @Param("sourceId") Long sourceId,
                     @Param("campusId") Long campusId,
                     @Param("idx") Integer idx,
                     @Param("content") String content,
                     @Param("embeddingStr") String embeddingStr);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM document_chunk WHERE source_type = :#{#type.name()} AND source_id = :sourceId)", nativeQuery = true)
    boolean existsBySourceTypeAndSourceId(@Param("type") AiSourceType type, @Param("sourceId") Long sourceId);

    @Query(value = """
            SELECT source_type as sourceType, source_id as sourceId, content, (embedding <-> cast(:embedding as vector)) AS distance 
            FROM document_chunk 
            WHERE ((source_type = 'NOTICE' AND campus_id IN (:noticeCampusIds)) 
               OR (source_type IN ('POST', 'PETITION') AND campus_id IN (:communityCampusIds)))
            AND source_type IN (:targetSourceTypes)
            ORDER BY distance ASC LIMIT :limit
            """, nativeQuery = true)
    List<ChunkSearchResult> findByVectorSimilarity(
            @Param("embedding") String embedding,
            @Param("targetSourceTypes") List<String> targetSourceTypes,
            @Param("noticeCampusIds") List<Long> noticeCampusIds,
            @Param("communityCampusIds") List<Long> communityCampusIds,
            @Param("limit") int limit);

    // 👇 [핵심 수정] 8:8:4 할당제, DISTINCT ON을 통한 원본글 당 베스트 청크 1개 제한, 그리고 좋아요/스크랩 부스팅 반영
    @Query(value = """
            WITH 
            NoticeScores AS (
                SELECT DISTINCT ON (dc.source_id)
                       dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, n.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(n.scrap_count, 0) * 0.01) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, n.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM document_chunk dc JOIN notice n ON dc.source_id = n.notice_id
                WHERE dc.source_type = 'NOTICE' AND dc.campus_id IN (:noticeCampusIds) AND dc.source_type IN (:targetSourceTypes)
                ORDER BY dc.source_id, 
                         (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                         - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, n.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                         - (COALESCE(n.scrap_count, 0) * 0.01) ASC
            ),
            NoticeRanked AS ( SELECT * FROM NoticeScores ORDER BY distance ASC LIMIT 8 ),

            PostScores AS (
                SELECT DISTINCT ON (dc.source_id)
                       dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, p.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(p.like_count, 0) * 0.001 + COALESCE(p.scrap_count, 0) * 0.005) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, p.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM document_chunk dc JOIN post p ON dc.source_id = p.post_id
                WHERE dc.source_type = 'POST' AND dc.campus_id IN (:communityCampusIds) AND dc.source_type IN (:targetSourceTypes)
                ORDER BY dc.source_id, 
                         (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                         - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, p.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                         - (COALESCE(p.like_count, 0) * 0.001 + COALESCE(p.scrap_count, 0) * 0.005) ASC
            ),
            PostRanked AS ( SELECT * FROM PostScores ORDER BY distance ASC LIMIT 8 ),

            PetitionScores AS (
                SELECT DISTINCT ON (dc.source_id)
                       dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, pt.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(pt.signature_count, 0) * 0.004) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, pt.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM document_chunk dc JOIN petition pt ON dc.source_id = pt.petition_id
                WHERE dc.source_type = 'PETITION' AND dc.campus_id IN (:communityCampusIds) AND dc.source_type IN (:targetSourceTypes)
                ORDER BY dc.source_id, 
                         (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                         - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, pt.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                         - (COALESCE(pt.signature_count, 0) * 0.004) ASC
            ),
            PetitionRanked AS ( SELECT * FROM PetitionScores ORDER BY distance ASC LIMIT 4 )

            SELECT * FROM NoticeRanked
            UNION ALL SELECT * FROM PostRanked
            UNION ALL SELECT * FROM PetitionRanked
            ORDER BY distance ASC
            """, nativeQuery = true)
    List<ChunkSearchResult> findByHybridSearch(
            @Param("embedding") String embedding,
            @Param("keywords") String[] keywords,
            @Param("targetSourceTypes") List<String> targetSourceTypes,
            @Param("noticeCampusIds") List<Long> noticeCampusIds,
            @Param("communityCampusIds") List<Long> communityCampusIds);
}