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

    // 🔴 [백엔드용] 게시판/청원 작성 시 청크 단위로 분리하여 768차원 벡터로 저장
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

    // 🔴 [검증용] 이미 청크가 저장되어 있는지 확인 (중복 방지)
    @Query(value = "SELECT EXISTS(SELECT 1 FROM document_chunk WHERE source_type = :#{#type.name()} AND source_id = :sourceId)", nativeQuery = true)
    boolean existsBySourceTypeAndSourceId(@Param("type") AiSourceType type, @Param("sourceId") Long sourceId);

    // 🔴 [Agentic Search] 캠퍼스 권한을 분리하여 완벽한 벡터 검색 수행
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
}