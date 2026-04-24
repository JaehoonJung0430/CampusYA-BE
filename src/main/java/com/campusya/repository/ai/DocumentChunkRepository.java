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

    // 🔴 [Agentic Search] 벡터 검색과 GIN 인덱스 키워드 검색을 결합한 하이브리드 검색 수행
    // 기존 findByVectorSimilarity 메서드를 대체합니다.
    @Query(value = """
            WITH KeywordScores AS (
                SELECT 
                    dc.chunk_id,
                    -- 여러 키워드가 모두 매칭될수록 점수가 눈덩이처럼 합산되도록 MAX가 아닌 SUM 사용
                    -- 본문(content) 뿐만 아니라, 조인된 notice/post/petition의 제목(title)까지 검사하여 최고점 반영
                    COALESCE(
                        (SELECT SUM(
                            GREATEST(
                                word_similarity(k.keyword, dc.content),
                                CASE 
                                    WHEN dc.source_type = 'NOTICE' THEN word_similarity(k.keyword, n.title)
                                    WHEN dc.source_type = 'POST' THEN word_similarity(k.keyword, p.title)
                                    WHEN dc.source_type = 'PETITION' THEN word_similarity(k.keyword, pt.title)
                                    ELSE 0 
                                END
                            )
                        ) 
                         FROM unnest(cast(:keywords as text[])) AS k(keyword)), 
                        0.0
                    ) AS keyword_score
                FROM document_chunk dc
                -- 각 소스 타입별 원본 테이블을 LEFT JOIN 하여 제목(title) 데이터를 끌어옵니다. (PK 조인이라 속도 저하 미미함)
                LEFT JOIN notice n ON dc.source_type = 'NOTICE' AND dc.source_id = n.notice_id
                LEFT JOIN post p ON dc.source_type = 'POST' AND dc.source_id = p.post_id
                LEFT JOIN petition pt ON dc.source_type = 'PETITION' AND dc.source_id = pt.petition_id
                WHERE ((dc.source_type = 'NOTICE' AND dc.campus_id IN (:noticeCampusIds)) 
                   OR (dc.source_type IN ('POST', 'PETITION') AND dc.campus_id IN (:communityCampusIds)))
                  AND dc.source_type IN (:targetSourceTypes)
            ),
            VectorScores AS (
                SELECT 
                    chunk_id,
                    (embedding <-> cast(:embedding as vector)) AS vector_distance
                FROM document_chunk
                WHERE ((source_type = 'NOTICE' AND campus_id IN (:noticeCampusIds)) 
                   OR (source_type IN ('POST', 'PETITION') AND campus_id IN (:communityCampusIds)))
                  AND source_type IN (:targetSourceTypes)
            )
            SELECT 
                dc.source_type as sourceType, 
                dc.source_id as sourceId, 
                dc.content as content, 
                -- 키워드 점수가 높을수록(1.0에 가까움) distance 값이 확 줄어들어 최상단으로 끌어올림
                (vs.vector_distance * 0.7) - (ks.keyword_score * 0.5) AS distance,
                ks.keyword_score AS keywordScore
            FROM document_chunk dc
            JOIN KeywordScores ks ON dc.chunk_id = ks.chunk_id
            JOIN VectorScores vs ON dc.chunk_id = vs.chunk_id
            ORDER BY distance ASC 
            LIMIT :limit
            """, nativeQuery = true)
    List<ChunkSearchResult> findByHybridSearch(
            @Param("embedding") String embedding,
            @Param("keywords") String[] keywords,
            @Param("targetSourceTypes") List<String> targetSourceTypes,
            @Param("noticeCampusIds") List<Long> noticeCampusIds,
            @Param("communityCampusIds") List<Long> communityCampusIds,
            @Param("limit") int limit);
}