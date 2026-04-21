# 06. 평가 및 로깅 (Evaluation & Logging)

**목적**: AI 응답의 품질을 평가하고, 모든 생성 과정을 로깅하는 방식 분석  
**읽는 시간**: ~10분

---

## 📊 평가 메커니즘

### 사용자 평가 (User Evaluation)

```
사용자가 AI 응답에 대해 피드백:

👍 (마음에 듦)
👎 (마음에 안 듦)
❓ (평가 안 함)
```

### 평가 데이터 저장

```
AiEvaluation 엔티티:

- message: 평가 대상 메시지 (M:1)
- user: 평가 사용자 (M:1)
- isLiked: true (👍) | false (👎) | null (미평가)
- reasonCode: 평가 이유 코드
  예: "ACCURATE", "HELPFUL", "TOO_LONG", "HALLUCINATION"
- comment: 사용자 선택적 코멘트
- userContext: 평가 당시 사용자 정보 (선택사항)
  예: { "gpa": 3.8, "grade": 2 }
- createdAt: 평가 시간
```

### 코드: 평가 저장

```java
@Override
@Transactional
public void evaluateMessage(Long messageId, 
    AiEvaluationRequestDto dto) {
    
    User user = getCurrentUser();
    AiChatMessage message = aiChatMessageRepository
        .findById(messageId)
        .orElseThrow(...);
    
    // 기존 평가가 있으면 업데이트
    Optional<AiEvaluation> existingEval = 
        aiEvaluationRepository.findByMessageAndUser(message, user);
    
    if (existingEval.isPresent()) {
        existingEval.get().updateEvaluation(
            dto.isLiked(), 
            dto.reasonCode(), 
            dto.comment(), 
            dto.userContext()
        );
    } else {
        AiEvaluation newEval = AiEvaluation.builder()
            .message(message)
            .user(user)
            .isLiked(dto.isLiked())
            .reasonCode(dto.reasonCode())
            .comment(dto.comment())
            .userContext(dto.userContext())
            .build();
        aiEvaluationRepository.save(newEval);
    }
}
```

### API 엔드포인트

```
POST /ai/messages/{messageId}/evaluate
{
  "isLiked": true,
  "reasonCode": "ACCURATE",
  "comment": "정확한 정보 감사합니다",
  "userContext": {
    "gpa": 3.8,
    "grade": 2,
    "question_category": "학업"
  }
}

DELETE /ai/messages/{messageId}/evaluation  (평가 취소)
```

---

## 📝 생성 로깅 (Generation Logging)

### AiGenerationLog 엔티티 구조

```
CREATE TABLE ai_generation_log (
    id BIGINT PRIMARY KEY,
    
    -- 연관 정보
    message_id BIGINT NOT NULL,        -- 어느 메시지인가?
    
    -- 작업 정보
    task_type VARCHAR(50),              -- ROUTER|CHAT|RE_RANKING|EMBEDDING
    model_name VARCHAR(100),            -- 어떤 모델 사용?
    prompt_version VARCHAR(50),         -- "v2.2_rag_rerank..."
    
    -- 파라미터
    temperature DECIMAL(3,2),           -- 0.0~1.0
    strategy VARCHAR(50),               -- ACCURACY, RECENCY, POPULAR
    
    -- 결과
    retrieved_sources JSON,             -- 검색 결과 메타데이터
    
    -- 성능
    latency INT,                        -- 실행 시간 (ms)
    
    -- 토큰 사용
    prompt_tokens INT,
    completion_tokens INT,
    total_tokens INT,
    
    -- 타임스탐프
    created_at TIMESTAMP
);
```

### 각 단계별 로깅

#### Stage 1: Router 로깅

```java
if (!forceSearch) {
    saveGenerationLog(
        aiMessage,              // 메시지 ID
        "ROUTER",               // taskType
        "gemini-2.0-flash-lite", // model
        "v2_agentic_router",    // promptVersion
        BigDecimal.ZERO,        // temperature
        null,                   // strategy (나중)
        null,                   // retrievedSources
        (int) routerLatency,    // latency (ms)
        null,                   // response object
        routerPTokens,          // prompt tokens
        routerCTokens,          // completion tokens
        routerTTokens           // total tokens
    );
}
```

#### Stage 3: Re-ranking 로깅

```java
saveGenerationLog(
    null,                       // message (아직 저장 안 됨)
    "RE_RANKING",               // taskType
    TITLE_GENERATION_MODEL,     // "gemini-2.0-flash-lite"
    "v2_rerank_with_history",   // promptVersion
    BigDecimal.ZERO,            // temperature
    null,                       // strategy
    null,                       // retrievedSources
    (int) latency,              // latency
    response,                   // llm response
    0, 0, 0                     // tokens
);
```

#### Stage 5: Chat 로깅

```java
saveGenerationLog(
    aiMessage,                  // 생성된 메시지
    "CHAT",                     // taskType
    mainModelName,              // 메인 모델명
    CURRENT_PROMPT_VERSION,     // "v2.2_rag_rerank_with_history"
    BigDecimal.valueOf(0.7),    // temperature
    routing.strategy().name(),  // 라우츠 전략
    jsonSources,                // JSON: 검색 결과
    (int) chatLatencyMs,        // latency
    null,                       // response
    0, 0, 0                     // tokens
);
```

---

## 📊 메트릭 분석

### 메트릭 1: 응답 시간 (Latency)

```sql
-- 지난 7일 평균 응답 시간
SELECT 
    DATE(created_at) as date,
    AVG(latency) as avg_latency_ms,
    MIN(latency) as min_latency_ms,
    MAX(latency) as max_latency_ms,
    COUNT(*) as response_count,
    
    -- 목표 달성률 (4초 이내)
    ROUND(100.0 * SUM(CASE WHEN latency <= 4000 THEN 1 ELSE 0 END) 
          / COUNT(*), 2) as pct_under_4s
    
FROM ai_generation_log
WHERE task_type = 'CHAT'
  AND created_at >= CURRENT_DATE - INTERVAL 7 DAY
GROUP BY DATE(created_at)
ORDER BY date DESC;

예상 결과:
date       | avg_latency | min  | max  | count | pct_under_4s
2026-04-21 | 3850ms      | 2100 | 7200 | 1200  | 87.5%
2026-04-20 | 3920ms      | 2050 | 7500 | 1180  | 84.7%
```

### 메트릭 2: 토큰 사용량

```sql
-- 일일 토큰 사용 추이
SELECT 
    DATE(created_at) as date,
    SUM(prompt_tokens) as total_prompt_tokens,
    SUM(completion_tokens) as total_completion_tokens,
    SUM(total_tokens) as total_tokens,
    COUNT(*) as num_responses,
    
    ROUND(SUM(total_tokens) / NULLIF(COUNT(*), 0), 0) as avg_tokens_per_response
    
FROM ai_generation_log
WHERE task_type = 'CHAT'
  AND created_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY DATE(created_at)
ORDER BY date DESC;

예상 결과:
date       | prompt_tokens | compl_tokens | total_tokens | responses | avg
2026-04-21 | 2.8M          | 1.4M         | 4.2M         | 1200      | 3500
2026-04-20 | 2.7M          | 1.3M         | 4.0M         | 1150      | 3478
```

### 메트릭 3: 사용자 만족도 (Like Rate)

```sql
-- 평가 분포 (최근 7일)
SELECT 
    is_liked,
    COUNT(*) as count,
    ROUND(100.0 * COUNT(*) / 
        SUM(COUNT(*)) OVER (), 2) as percentage
FROM ai_evaluation
WHERE created_at >= CURRENT_DATE - INTERVAL 7 DAY
GROUP BY is_liked
ORDER BY is_liked DESC;

예상 결과:
is_liked | count | percentage
true     | 672   | 62.5%        ← 목표: > 60%
false    | 256   | 23.8%
(null)   | 148   | 13.7%        ← 평가 안 함
─────────────────────────────
합계     | 1076
```

### 메트릭 4: 환각 빈도 (Hallucination Rate)

```sql
-- 잘못된 Citation 포함된 응답 추적
SELECT 
    DATE(created_at) as date,
    SUM(CASE WHEN has_incorrect_citation = true THEN 1 ELSE 0 END) as hallucination_count,
    COUNT(*) as total_responses,
    ROUND(
        100.0 * SUM(CASE WHEN has_incorrect_citation = true THEN 1 ELSE 0 END) 
        / COUNT(*), 2
    ) as hallucination_rate
FROM ai_generation_log
WHERE task_type = 'CHAT'
  AND created_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY DATE(created_at)
ORDER BY date DESC;

목표: < 1% (또는 0%)
```

### 메트릭 5: 검색 재순위 효과

```sql
-- 재순위 전후 관련성 비교
SELECT 
    'Before Re-ranking' as stage,
    ROUND(AVG(CASE 
        WHEN likes_count > 10 THEN 1 
        WHEN likes_count < 3 THEN 0.3
        ELSE 0.7 
    END), 3) as relevance_score
FROM posts
WHERE chunk_position <= 20            -- 검색만 한 경우

UNION ALL

SELECT 
    'After Re-ranking' as stage,
    ROUND(AVG(CASE 
        WHEN likes_count > 10 THEN 1 
        WHEN likes_count < 3 THEN 0.3
        ELSE 0.7 
    END), 3) as relevance_score
FROM posts
WHERE chunk_position <= 6             -- 재순위 후 최종 6개

예상 결과:
stage                 | relevance_score
Before Re-ranking     | 0.742
After Re-ranking      | 0.891
개선율                | +20%
```

---

## 🚨 모니터링 알림 설정

### Alert 1: 응답 시간 증가

```
조건: 24시간 평균 latency > 5초
액션:
  1. 알림 발송 (Slack, Email)
  2. 근본 원인 조사
     - Re-ranking이 병목?
     - Vector DB 느려짐?
     - 모델 API 지연?
  3. 즉시 조치
     - 동시성 제한
     - 모델 변경
```

### Alert 2: 사용자 만족도 저하

```
조건: 7일 "좋아요" 비율 < 50%
액션:
  1. 평가 이유 코드 분석
     SELECT reason_code, COUNT(*) FROM ai_evaluation 
     WHERE is_liked = false GROUP BY reason_code;
  2. 가장 많은 이유 대처
     - "TOO_LONG" → max_tokens 감소
     - "INACCURATE" → 프롬프트 개선
     - "HALLUCINATION" → Citation 규칙 강화
```

### Alert 3: 환각 증가

```
조건: 24시간 hallucination_rate > 2%
액션 (즉시):
  1. Citation 규칙 재점검
  2. 온도 낮춤 (0.7 → 0.5)
  3. 프롬프트 버전 롤백
```

---

## 🔍 로그 분석 쿼리

### 쿼리 1: 모델별 성능 비교

```sql
SELECT 
    model_name,
    task_type,
    COUNT(*) as count,
    ROUND(AVG(latency), 0) as avg_latency_ms,
    ROUND(SUM(prompt_tokens + completion_tokens) / COUNT(*), 0) as avg_tokens,
    ROUND(AVG(total_tokens) * 0.00003, 4) as avg_cost_usd
FROM ai_generation_log
WHERE created_at >= CURRENT_DATE - INTERVAL 7 DAY
GROUP BY model_name, task_type
ORDER BY avg_latency_ms DESC;
```

### 쿼리 2: 프롬프트 버전별 성과

```sql
SELECT 
    prompt_version,
    COUNT(*) as usage_count,
    ROUND(AVG(latency), 0) as avg_latency,
    
    -- 긍정 평가 비율
    ROUND(100.0 * SUM(CASE 
        WHEN (SELECT is_liked FROM ai_evaluation 
              WHERE message_id = ai_generation_log.message_id) = true 
        THEN 1 ELSE 0 END) / NULLIF(COUNT(*), 0), 1) as like_rate_pct,
    
    -- 평균 코스트
    ROUND(SUM(total_tokens) * 0.00003 / COUNT(*), 4) as avg_cost_usd
    
FROM ai_generation_log
WHERE task_type = 'CHAT'
  AND prompt_version IS NOT NULL
  AND created_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY prompt_version
ORDER BY like_rate_pct DESC;
```

### 쿼리 3: 검색 전략별 효과

```sql
SELECT 
    strategy,
    COUNT(*) as usage_count,
    ROUND(AVG(latency), 0) as avg_latency_ms,
    
    -- 선택된 결과 수
    ROUND(AVG(JSON_ARRAY_LENGTH(retrieved_sources)), 1) as avg_results,
    
    -- 좋아요 비율
    ROUND(100.0 * SUM(CASE 
        WHEN (SELECT is_liked FROM ai_evaluation e 
              WHERE e.message_id = l.message_id) = true 
        THEN 1 ELSE 0 END) / COUNT(*), 1) as like_rate_pct
    
FROM ai_generation_log l
WHERE task_type = 'CHAT'
  AND created_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY strategy
ORDER BY like_rate_pct DESC;
```

---

## 📈 개선 사례 연구

### Case 1: 응답 시간 최적화

```
문제: 평균 응답 시간 5.2초 (목표 4초)

분석:
  - Router: 200ms (정상)
  - Re-ranking: 650ms → 병목 ⚠️
  - Chat: 3200ms (정상)

해결책:
  1. Re-ranking 온도 변경 (0.0 → 0.1)
     → 약간 더 빨라짐 (40ms 절감)
  
  2. 후보 청크 수 감소 (20 → 15)
     → LLM 입력 크기 줄임 (80ms 절감)
  
  3. 대화 이력 크기 제한 (2000 → 1000자)
     → 프롬프트 토큰 감소 (120ms 절감)

결과:
  Before: 5.2초
  After: 3.95초 ✓
  개선: 24% 감소

비용 영향:
  토큰 절감: 약 15%
  월간 절감: ~$1.50
```

### Case 2: 정확도 개선

```
문제: 환각 빈도 2.3% (목표 < 1%)

분석:
  평가 코드 분류:
    - HALLUCINATION: 45%
    - TOO_VAGUE: 35%
    - INCOMPLETE: 20%

해결책:
  1. Citation 규칙 강화
     "절대 없는 번호 창작 금지" 추가 강조
  
  2. 온도 낮춤 (0.7 → 0.5)
     → 더 보수적인 답변
  
  3. 검색 임계값 강화 (0.65 → 0.60)
     → 노이즈 감소

결과:
  Before: 2.3%
  After: 0.8% ✓
  개선: 65% 감소
```

---

## 🎯 대시보드 메트릭

### 실시간 모니터링 대시보드 (추천 메트릭)

```
┌────────────────────────────────────────────────────┐
│         CAMPUSYA AI PERFORMANCE DASHBOARD          │
├────────────────────────────────────────────────────┤
│                                                     │
│  ⏱️  Average Response Time                         │
│      3.85s / 4.0s target   ✓ (96%)               │
│                                                     │
│  😊 User Satisfaction (Like Rate)                  │
│      62.5% / 60% target   ✓ (104%)               │
│                                                     │
│  👻 Hallucination Rate                            │
│      0.8% / 1.0% target   ✓ (80%)                │
│                                                     │
│  💰 Daily Token Usage                             │
│      4.2M tokens / 5M budget ✓ (84%)             │
│                                                     │
│  🔍 Search Hit Rate                               │
│      78% (검색 수행했을 때 결과 있음)              │
│                                                     │
│  📊 Model Performance                             │
│      gemini-2.0-flash: 3.8s ✓                    │
│      gemini-2.0-flash-lite: 200ms (router) ✓    │
│                                                     │
└────────────────────────────────────────────────────┘
```

---

## 🔐 데이터 보호 및 개인정보

### 로깅 정책

```
저장 O:
  ✓ 모델명, 프롬프트 버전
  ✓ 응답 시간, 토큰 사용량
  ✓ 검색 결과 메타데이터 (제목, 링크만)
  ✓ 사용자 평가 (좋아요/싫어요)

저장 X:
  ✗ 사용자의 실제 GPA, 강의 이력
  ✗ 검색 쿼리 원문
  ✗ AI 응답 전체 텍스트 (보안)
  ✗ 대화 이력 원문

예시:
  저장됨: "message_id=123, task_type=CHAT, latency=3500ms"
  저장 안 됨: "[사용자의 GPA=3.8 정보]"
```

### GDPR / 개인정보보호법 준수

```
사용자 요청 시:
  1. 자신이 생성한 모든 로그 조회 가능
  2. 평가 기록 삭제 가능
  3. 채팅 이력 삭제 가능
  
API:
  DELETE /ai/messages/{messageId}    (메시지 + 로그 삭제)
  DELETE /ai/chat-rooms/{roomId}     (채팅방 전체 삭제)
```

---

## 🎓 다음 학습

더 깊이 있는 이해:

1. **모니터링 설정** → (별도 운영 가이드)
2. **성능 최적화** → [02_Models-And-Configs.md](02_Models-And-Configs.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
