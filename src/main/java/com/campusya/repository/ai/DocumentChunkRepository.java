package com.campusya.repository.ai;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.dto.ai.ChunkSearchResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;

@Repository
public interface DocumentChunkRepository extends JpaRepository<com.campusya.domain.ai.AiChatRoom, Long> {

    interface ChunkContentResult {
        Long getSourceId();
        Integer getChunkIndex();
        String getContent();
    }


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

    //  8:8:4 할당제, DISTINCT ON을 통한 원본글 당 베스트 청크 1개 제한, 그리고 좋아요/스크랩 부스팅
    @Query(value = """
            WITH 
            NoticeCandidates AS (
                SELECT source_type, source_id, chunk_index, content, embedding, campus_id
                FROM document_chunk
                WHERE source_type = 'NOTICE' AND campus_id IN (:noticeCampusIds) AND source_type IN (:targetSourceTypes)
                ORDER BY embedding <-> cast(:embedding as vector) ASC
                LIMIT 100
            ),
            NoticeScores AS (
                SELECT dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content, dc.chunk_index as chunkIndex,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, n.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(n.scrap_count, 0) * 0.01) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, n.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM NoticeCandidates dc JOIN notice n ON dc.source_id = n.notice_id
                ORDER BY distance ASC
            ),
            NoticeRanked AS ( SELECT * FROM NoticeScores ORDER BY distance ASC LIMIT 8 ),

            PostCandidates AS (
                SELECT source_type, source_id, chunk_index, content, embedding, campus_id
                FROM document_chunk
                WHERE source_type = 'POST' AND campus_id IN (:communityCampusIds) AND source_type IN (:targetSourceTypes)
                ORDER BY embedding <-> cast(:embedding as vector) ASC
                LIMIT 100
            ),
            PostScores AS (
                SELECT dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content, dc.chunk_index as chunkIndex,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, p.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(p.like_count, 0) * 0.001 + COALESCE(p.scrap_count, 0) * 0.005) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, p.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM PostCandidates dc JOIN post p ON dc.source_id = p.post_id
                ORDER BY distance ASC
            ),
            PostRanked AS ( SELECT * FROM PostScores ORDER BY distance ASC LIMIT 8 ),

            PetitionCandidates AS (
                SELECT source_type, source_id, chunk_index, content, embedding, campus_id
                FROM document_chunk
                WHERE source_type = 'PETITION' AND campus_id IN (:communityCampusIds) AND source_type IN (:targetSourceTypes)
                ORDER BY embedding <-> cast(:embedding as vector) ASC
                LIMIT 100
            ),
            PetitionScores AS (
                SELECT dc.source_type as sourceType, dc.source_id as sourceId, dc.content as content, dc.chunk_index as chunkIndex,
                       (dc.embedding <-> cast(:embedding as vector)) * 0.7 
                       - (COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, pt.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0)) * 0.5 
                       - (COALESCE(pt.signature_count, 0) * 0.004) AS distance,
                       COALESCE((SELECT SUM(GREATEST(word_similarity(k.keyword, dc.content), word_similarity(k.keyword, pt.title))) FROM unnest(cast(:keywords as text[])) AS k(keyword)), 0.0) AS keywordScore
                FROM PetitionCandidates dc JOIN petition pt ON dc.source_id = pt.petition_id
                ORDER BY distance ASC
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

    // 특정 문서의 지정된 인덱스 청크들만 추출 (Sliding Window 병합용)
    @Query(value = """
            SELECT chunk_index AS chunkIndex, content 
            FROM document_chunk 
            WHERE source_type = :sourceType AND source_id = :sourceId AND chunk_index IN (:indices) 
            ORDER BY chunk_index ASC
            """, nativeQuery = true)
    List<ChunkContentResult> findChunksBySourceAndIndices(
            @Param("sourceType") String sourceType, 
            @Param("sourceId") Long sourceId, 
            @Param("indices") Collection<Integer> indices);

    @Query(value = "SELECT source_id as sourceId, chunk_index as chunkIndex, content " +
                   "FROM document_chunk " +
                   "WHERE source_type = :sourceType " +
                   "AND source_id IN :sourceIds " +
                   "AND chunk_index IN :indices " +
                   "ORDER BY source_id, chunk_index", nativeQuery = true)
    List<ChunkContentResult> findChunksBySourceIdsAndIndices(
            @org.springframework.data.repository.query.Param("sourceType") String sourceType,
            @org.springframework.data.repository.query.Param("sourceIds") java.util.List<Long> sourceIds,
            @org.springframework.data.repository.query.Param("indices") java.util.Collection<Integer> indices);
}