# 04. 검색 및 재순위 (Retrieval & Ranking)

**목적**: 벡터 검색, 임베딩, 재순위 알고리즘의 상세 분석  
**읽는 시간**: ~10분

---

## 🔍 검색 시스템 개요

```
CampusYA의 검색은 3단계로 구성:

① EMBEDDING STAGE
   입력: 텍스트 (검색 쿼리 또는 문서 청크)
   출력: 768차원 벡터
   
② RETRIEVAL STAGE
   입력: 쿼리 벡터
   출력: 상위 15개 청크 (벡터 유사도 기반)
   
③ RE-RANKING STAGE
   입력: 후보 20개 청크 + 컨텍스트
   출력: 상위 6개 청크 (LLM 평가)
```

---

## 🧬 EMBEDDING (임베딩)

### 목적
텍스트를 벡터(수 배열)로 변환하여 **의미 기반 검색** 가능

### 모델: `gemini-embedding-001`

```yaml
모델명: gemini-embedding-001
차원: 768 (768개 숫자)
입력 제한: 2048 토큰 (약 9,000자)
특징: 멀티랭귀지 지원 (한국어 포함)
```

### 벡터의 의미

```
텍스트: "UI 설계 과목은 정말 재미있어요"

→ [0.123, -0.456, 0.789, ..., -0.234] (768개 숫자)
  
각 숫자의 의미:
  - 첫 번째: 긍정/부정 정도
  - 두 번째: 교과목 & 교육 관련성
  - 세 번째: 감정 강도
  - ...
  - 768번째: 추상적 의미 특성

비슷한 텍스트 → 비슷한 벡터
"UI 설계는 흥미로워요" → 비슷한 벡터 (코사인 거리 작음)
"데이터베이스가 어렵다" → 다른 벡터 (코사인 거리 큼)
```

### 코드 구현

```java
public List<Double> generateEmbedding(String text) {
    if (text == null || text.trim().isEmpty()) return null;
    
    long startTime = System.currentTimeMillis();
    try {
        // 길잠 제한: 9000자
        String safeText = text.length() > 9000 
            ? text.substring(0, 9000) 
            : text;
        
        // 임베딩 모델 호출
        var config = EmbedContentConfig.builder()
            .outputDimensionality(768)
            .build();
        
        var response = client.models.embedContent(
            EMBEDDING_MODEL,  // "gemini-embedding-001"
            safeText,
            config
        );
        
        long latency = System.currentTimeMillis() - startTime;
        
        // 로깅
        saveGenerationLog(null, "EMBEDDING", EMBEDDING_MODEL, 
            "v1_embedding", null, null, null, (int) latency, 
            null, 0, 0, 0);
        
        // 벡터 반환
        if (response.embeddings().isPresent() && 
            !response.embeddings().get().isEmpty()) {
            List<Float> floatList = response.embeddings()
                .get().get(0).values().orElse(null);
            return floatList.stream()
                .map(Float::doubleValue)
                .collect(Collectors.toList());
        }
        return null;
        
    } catch (Exception e) {
        log.error("Embedding Generation Failed: {}", e.getMessage());
        return null;
    }
}
```

### 성능 메트릭

```
임베딩 생성 시간:
  - 짧은 텍스트 (< 1000자): 80-150ms
  - 중간 텍스트 (1000-5000자): 150-300ms
  - 긴 텍스트 (5000-9000자): 250-400ms

비용:
  - $0.02 per 1M tokens (매우 저렴)
  - 한 문서 청크 (~500자) 임베딩: 1센트 미만
```

---

## 🔎 RETRIEVAL (벡터 검색)

### 목적
임베딩된 쿼리와 유사한 문서 청크들을 Vector DB에서 빠르게 검색

### Vector DB: PostgreSQL + pgvector

```sql
-- document_chunks 테이블 구조
CREATE TABLE document_chunks (
    id BIGINT PRIMARY KEY,
    source_type VARCHAR(20),        -- NOTICE, POST, PETITION
    source_id BIGINT,               -- 원본 문서 ID
    content TEXT,                   -- 청크 텍스트
    embedding vector(768),          -- 768차원 벡터 ← pgvector
    created_at TIMESTAMP,
    ...
);

-- 유사도 검색 인덱스
CREATE INDEX ON document_chunks 
USING ivfflat (embedding vector_cosine_ops);
```

### 검색 쿼리

```sql
-- 유사도 검색 (코사인 거리)
SELECT 
    id,
    source_type,
    source_id,
    content,
    1 - (embedding <=> query_vector) AS similarity,
    embedding <=> query_vector AS distance
FROM document_chunks
WHERE source_type IN ('NOTICE', 'POST')
  AND campus_id IN (${communityScope})
  AND availability = 'ACTIVE'
ORDER BY embedding <=> query_vector  -- 코사인 거리 순
LIMIT 15;

-- 거리 < 0.65이면 관련성 높음
-- 거리 >= 0.65이면 노이즈 (제외)
```

### 코드 구현

```java
// 각 검색 쿼리별로 병렬 실행
List<CompletableFuture<List<ChunkSearchResult>>> futures = 
    routing.searchQueries().stream()
    .map(query -> CompletableFuture.supplyAsync(() -> {
        // 1. 쿼리 임베딩
        List<Double> vector = generateEmbedding(query);
        
        // 2. 벡터 검색
        if (vector != null) {
            return documentChunkRepository.findByVectorSimilarity(
                vector.toString(),
                targetSourceTypes,        // [NOTICE, POST]
                noticeScopeIds,          // 학교 범위
                communityScopeIds,       // 캠퍼스 범위
                15                       // top 15
            );
        }
        return Collections.emptyList();
    }, aiTaskExecutor))  // 스레드 풀에서 비동기 실행
    .collect(Collectors.toList());

// 모든 쿼리의 결과 통합
List<ChunkSearchResult> rawResults = futures.stream()
    .map(CompletableFuture::join)  // 모든 작업 대기
    .flatMap(List::stream)
    .collect(Collectors.toList());
// 최대 15 * searchQueries.size()개 청크 수집
```

### 중복 제거 & 필터링

```java
private void deduplicateAndFilter(List<ChunkSearchResult> rawResults) {
    Map<String, ChunkSearchResult> uniqueCandidates = new HashMap<>();
    
    for (ChunkSearchResult res : rawResults) {
        // 키: 같은 출처와 내용은 하나만
        String key = res.getSourceType() + "-" + 
                     res.getSourceId() + "-" + 
                     res.getContent().hashCode();
        
        // 같은 키면 거리 작은 것만 유지
        if (!uniqueCandidates.containsKey(key) || 
            uniqueCandidates.get(key).getDistance() > res.getDistance()) {
            uniqueCandidates.put(key, res);
        }
    }
    
    // 필터링: 거리 >= 0.65는 제외 (노이즈)
    List<ChunkSearchResult> sortedCandidates = 
        uniqueCandidates.values().stream()
        .filter(c -> c.getDistance() < 0.65)
        .sorted(Comparator.comparingDouble(ChunkSearchResult::getDistance))
        .collect(Collectors.toList());
    
    // 상위 20개만 재순위로 보냄
    int limit = Math.min(20, sortedCandidates.size());
    return sortedCandidates.subList(0, limit);
}
```

### 검색 관련 파라미터

```yaml
검색 결과 개수:
  - 각 쿼리당: 15개 (top 15)
  - 여러 쿼리 통합 후: 최대 20개
  - 재순위 후: 6개

유사도 임계값:
  - distance < 0.65: 포함 (관련성 높음)
  - distance >= 0.65: 제외 (노이즈)

조정 가능 여부:
  ✓ 가능 (설정 파일에서 조정 가능)
```

---

## 🏆 RE-RANKING (LLM 재순위)

### 목적
벡터 유사도만으로는 놓칠 수 있는 **미묘한 관련성**을 LLM이 직접 평가

### 왜 재순위가 필요한가?

```
시나리오: "UI 설계 과목이 쉬워?"

벡터 검색 결과 순서:
1️⃣ "UI 설계는 교수님께서 매우 열정적으로..."
    (단어 유사도는 높으나 난이도 정보 없음)

2️⃣ "이 과목의 난이도는 중하입니다"
    (직접적인 답이지만, 단어 유사도는 낮음)

3️⃣ "데이터베이스는 정말 어렵습니다"
    (난이도 단어는 포함하지만 과목 다름)

재순위 없으면:
  ✗ 1번이 1순위로 유지 (부정확)

LLM 재순위 후:
  ✓ 2번이 1순위로 상향 (정확)
```

### 재순위 알고리즘

```python
def rerank(question, history, candidates):
    
    # 최적화 1: 3개 이하면 재순위 스킵
    if len(candidates) <= 3:
        return candidates  # 재순위 비용 절감
    
    # 프롬프트 구성
    prompt = build_reranking_prompt(
        question=question,          # 사용자 질문
        history=history,            # 대화 이력 (있으면)
        candidates=candidates       # 20개 후보 청크
    )
    
    # LLM 호출
    response = llm.generate(
        model="gemini-2.0-flash-lite",
        prompt=prompt,
        temperature=0.0             # 일관된 판단
    )
    
    # 응답 파싱: "2,0,5,1" → [2, 0, 5, 1]
    ids = parse_comma_separated(response.text())
    
    # 원본 candidates 재정렬
    reranked = []
    for id in ids:
        if 0 <= id < len(candidates):
            reranked.append(candidates[id])
    
    # 파싱 실패 시 원본 반환
    return reranked if reranked else candidates[:6]
```

### 프롬프트 구조

```
You are an expert Re-ranking Agent.

[Conversation History]
{대화 이력 있으면 포함}

[User Question]
UI 설계 과목이 쉬워?

[Candidate Chunks]
[ID: 0] "UI 설계는 교수님께서..."
[ID: 1] "이 과목 난이도는 중하입니다"
[ID: 2] "데이터베이스는 정말 어렵습니다"
...
[ID: 19] ...

[Task]
Return ONLY comma-separated IDs of most relevant chunks,
in descending order. Max 6 IDs.

Example: 1,0,5,3,2
```

### 코드 구현

```java
private List<ChunkSearchResult> reRankChunks(
    String question, 
    String history, 
    List<ChunkSearchResult> candidates) {
    
    if (candidates.isEmpty()) 
        return Collections.emptyList();
    
    // 최적화: 3개 이하면 재순위 스킵
    if (candidates.size() <= 3) 
        return candidates;
    
    // 프롬프트 구성
    StringBuilder prompt = new StringBuilder(
        "You are an expert Re-ranking Agent. " +
        "Rate the relevance of each candidate chunk...\n"
    );
    
    // 대화 이력 포함 (있으면)
    if (history != null && !history.isBlank() && 
        !history.equals("No history.")) {
        prompt.append("[Conversation History]\n")
              .append(history)
              .append("\n\n");
    }
    
    // 질문
    prompt.append("[User Question]\n")
          .append(question)
          .append("\n\n[Candidate Chunks]\n");
    
    // 후보 청크들 (ID 번호 매김)
    for (int i = 0; i < candidates.size(); i++) {
        prompt.append(String.format("[ID: %d] %s\n", 
            i, 
            candidates.get(i).getContent()
                .replace("\n", " ")  // 줄바꿈 제거
        ));
    }
    
    // 작업 지침
    prompt.append("\n[Task]\n").append(
        "Return ONLY a comma-separated list of the IDs " +
        "of the most relevant chunks, in descending order " +
        "of relevance. Do not include irrelevant IDs. Max 6 IDs. " +
        "Example: 2,0,5,1"
    );
    
    long startTime = System.currentTimeMillis();
    try {
        // LLM 호출
        var response = client.models.generateContent(
            TITLE_GENERATION_MODEL,  // "gemini-2.0-flash-lite"
            prompt.toString(),
            GenerateContentConfig.builder()
                .temperature(0.0f)  // 결정론적
                .build()
        );
        
        long latency = System.currentTimeMillis() - startTime;
        
        // 로깅
        saveGenerationLog(null, "RE_RANKING", 
            TITLE_GENERATION_MODEL, 
            "v2_rerank_with_history", 
            BigDecimal.ZERO, null, null, 
            (int) latency, response, 0, 0, 0);
        
        // 응답 파싱
        String text = response.text().trim();
        List<ChunkSearchResult> reranked = new ArrayList<>();
        
        String[] ids = text.split(",");
        for (String idStr : ids) {
            try {
                int id = Integer.parseInt(idStr.trim());
                if (id >= 0 && id < candidates.size()) {
                    reranked.add(candidates.get(id));
                }
            } catch (Exception ignored) {}
        }
        
        // 재순위 실패 시 원본에서 상위 6개
        return reranked.isEmpty() 
            ? candidates.subList(0, Math.min(6, candidates.size())) 
            : reranked;
            
    } catch (Exception e) {
        log.warn("Re-ranking failed, returning original sorted candidates.", e);
        return candidates.subList(0, Math.min(6, candidates.size()));
    }
}
```

### 성능 최적화

```java
// 최적화 1: 예비 재순위 스킵
if (candidates.size() <= 3) {
    return candidates;  // GRE 비용 75% 절감
}

// 최적화 2: 대화 이력 크기 제한
String shortHistory = (history != null && history.length() > 2000)
    ? history.substring(0, 2000)
    : history;

// 최적화 3: 후보 청크 길이 제한
candidates = candidates.stream()
    .map(c -> c.withContent(
        c.getContent().length() > 500
            ? c.getContent().substring(0, 500) + "..."
            : c.getContent()
    ))
    .collect(Collectors.toList());
```

---

## 📊 검색 효율성 분석

### 단계별 레이턴시

```
┌─────────────────────────┬──────┬──────┬───────┐
│      단계               │ 최소 │ 최대 │ 평균  │
├─────────────────────────┼──────┼──────┼───────┤
│ 임베딩 생성 (쿼리)      │ 80ms │ 300ms│ 150ms │
│ 벡터 DB 검색 (15개)     │ 50ms │ 200ms│ 100ms │
│ 중복 제거               │ 5ms  │ 50ms │ 20ms  │
│ 재순위 (LLM)           │ 200ms│ 800ms│ 450ms │
│ 메타데이터 바인딩       │ 10ms │ 100ms│ 50ms  │
├─────────────────────────┼──────┼──────┼───────┤
│ **합계**                │ 345ms│ 1.45s│ 770ms │
└─────────────────────────┴──────┴──────┴───────┘
```

### 병렬 처리의 효과

```
순차 처리:
  쿼리1 임베딩(150ms) + 검색(100ms)
  + 쿼리2 임베딩(150ms) + 검색(100ms)
  + 쿼리3 임베딩(150ms) + 검색(100ms)
  = 750ms

병렬 처리 (CompletableFuture):
  max(쿼리1, 쿼리2, 쿼리3) 
  = max(250ms, 250ms, 250ms)
  + 합치기(50ms)
  = 300ms

⏱️ **3배 빠름!**
```

---

## 🎯 검색 품질 평가

### 메트릭 1: Precision@K

```
상황: 사용자 "UI 설계 어려워?"에 대해
재순위 후 상위 6개 중 4개가 관련성 높음

Precision@6 = 4/6 = 67%

목표: > 70%
```

### 메트릭 2: NDCG (Normalized Discounted Cumulative Gain)

```
더 정확한 순위 평가

이상적 순서: [높음, 높음, 높음, 낮음, 낮음, 낮음]
실제 순서:   [높음, 낮음, 높음, 높음, 낮음, 낮음]

계산: 더 위쪽에 관련 결과가 있을수록 높은 점수
점수: 0.85 (만점 1.0)
```

### 메트릭 3: MRR (Mean Reciprocal Rank)

```
첫 관련 결과의 위치를 기준

예시:
  - 1위 관련: MRR = 1/1 = 1.0 (완벽)
  - 2위 관련: MRR = 1/2 = 0.5
  - 4위 관련: MRR = 1/4 = 0.25

목표: > 0.8
```

---

## 🔧 튜닝 포인트

### 파라미터 1: 임계값 (Threshold)

```yaml
현재: 0.65
조정:
  0.50 (매우 엄격)   → 정확도 ⬆️, 결과 수 ⬇️
  0.60 (엄격)       → 균형
  0.65 (현재)       → ✓ 추천
  0.70 (관대)       → 정확도 ⬇️, 결과 수 ⬆️
```

### 파라미터 2: 검색 결과 개수

```yaml
현재:
  - 임베딩 후: 15개/쿼리
  - 통합 후: 20개
  - 재순위 후: 6개

조정 전략:
  결과 적음   → k값 증가 (15→20, 20→30)
  비용 높음   → k값 감소 (15→10, 20→15)
```

### 파라미터 3: 재순위 온도

```yaml
현재: 0.0 (항상 같은 판단)

변경 이유:
  0.0 (현재) → 일관된 순위
  0.1        → 약간의 다양성 + 일관성
  0.3↑       → 권장하지 않음 (불안정)
```

---

## 🎓 다음 학습

더 깊이 있는 이해:

1. **맥락 주입** → [05_Context-Injection.md](05_Context-Injection.md)
2. **로깅 및 모니터링** → [06_Evaluation-And-Logging.md](06_Evaluation-And-Logging.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
