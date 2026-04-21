# 02. 모델 및 설정값 (Models & Configs)

**목적**: 사용되는 모든 모델, 하이퍼파라미터, 설정값의 상세 정리  
**읽는 시간**: ~8분

---

## 🤖 모델 선택 매트릭스

```
┌─────────────────────────────────────────────────────────────────────────┐
│                                                                           │
│  작업          │   모델명               │ Temp  │  역할                │
│  ─────────────────────────────────────────────────────────────────────  │
│  라우팅        │  gemini-2.0-flash-lite│ 0.0   │ 일관된 라우팅 판정  │
│  임베딩        │  gemini-embedding-001 │ N/A   │ 벡터화 (768차원)   │
│  재순위        │  gemini-2.0-flash-lite│ 0.0   │ 관련성 재평가       │
│  제목생성      │  gemini-2.0-flash-lite│ 0.0   │ 채팅방 제목 자동생성│
│  답변생성      │  mainModelName*      │ 0.7   │ 최종 사용자 응답    │
│                                                                           │
│  * mainModelName = application.yml의 ai.google.chat.model-name 설정값  │
│                                                                           │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 🔧 각 모델의 상세 설정

### 1. Router Model: `gemini-2.0-flash-lite`

#### 역할
라우팅 판정: 검색 필요 여부, 검색 타입, 검색 쿼리 생성

#### 하이퍼파라미터
```yaml
model_name: "gemini-2.0-flash-lite"
temperature: 0.0          # 결정론적 (항상 같은 결과)
max_tokens: 2048          # 제한 없음, 프롬프트에서만 제어
top_p: 1.0                # 디폴트
top_k: 40                 # 디폴트
```

#### 선택 이유
- ✅ **가볍고 빠름**: flash-lite는 일반 flash보다 빠름 (300ms vs 500ms)
- ✅ **충분한 능력**: 라우팅 같은 structured 작업에는 충분
- ✅ **비용 효율**: General knowledge 작업보다 저렴
- ✅ **일관성**: temperature=0.0으로 결정론적 처리

#### 용도별 상세

**용도 1: 검색 라우팅 (classify)**
```
입력: 질문, 대화이력, 현재문서
출력: JSON (intents, searchQueries, strategy, needsSearch)
특징: 구조화된 출력 (schema 사용)
```

**용도 2: 재순위 (re-ranking)**
```
입력: 질문, 대화이력, 후보청크
출력: 관련성 높은 청크 ID들 (쉼표 구분)
특징: 여러 후보 비교 평가
```

**용도 3: 제목 생성 (generateTitle)**
```
입력: 사용자 첫 질문
출력: 짧은 채팅방 제목
특징: 창의성 낮음 (0.0 temp)
```

---

### 2. Embedding Model: `gemini-embedding-001`

#### 역할
텍스트를 768차원 벡터로 변환 (검색용)

#### 하이퍼파라미터
```yaml
model_name: "gemini-embedding-001"
output_dimensionality: 768  # 벡터 차원
max_input_tokens: 2048      # 입력 제한 (9000자로 제한됨)
```

#### 특징

```
차원: 768차원
  → 충분한 의미정보 캡슐화
  → 너무 크지 않아서 검색 속도 양호

멀티랭귀지 지원:
  → 한국어 검색 최적화
  
안정성:
  → 같은 텍스트 → 항상 같은 벡터
```

#### 벡터화 프로세스

```python
def generate_embedding(text):
    if len(text) > 9000:
        text = text[:9000]  # 길이 제한
    
    config = EmbedContentConfig.builder()
        .outputDimensionality(768)
        .build()
    
    response = client.models.embedContent(
        EMBEDDING_MODEL, 
        text, 
        config
    )
    
    # 반환: List<Double> (768개)
    return response.embeddings[0].values
```

#### 비용
```
0.02 USD / 1M tokens
(라우팅/생성 모델보다 훨씬 저렴)
```

---

### 3. Main Chat Model: `gemini-2.0-flash` (설정값)

#### 역할
최종 사용자 응답 생성

#### 하이퍼파라미터
```yaml
model_name: "${ai.google.chat.model-name}"  # application.yml에서 설정
temperature: 0.7          # 자연스럽고 다양하게
max_output_tokens: 4096   # 최대 응답 길이
top_p: 1.0                # 디폴트
```

#### Temperature 선택 이유: 0.7

```
온도 설명:
  0.0 = 결정론적 (항상 같은 답)
  0.5 = 균형 (자연스럽고 일관됨)
  0.7 = 자연스러움 + 약간 창의성 ✓
  1.0+ = 매우 창의적 (일관성 낮음)

0.7을 선택한 이유:
  ✅ 학교 정보성 질문 → 일관성 필요 (너무 낮은 온도는 딱딱함)
  ✅ 일상 대화 → 자연스러움 필요 (높은 온도)
  ✅ 같은 질문 → 약간 다른 표현 (환각은 아니면서)
```

#### Max Tokens 선택 이유: 4096

```
4096토큰 ≈ 대략 2500-3000단어 ≈ A4 2장 분량

충분한 이유:
  ✅ 대부분의 대학 정보 질문: 500-1500 토큰
  ✅ 상세 설명 필요한 경우: 2000-3000 토큰
  ✅ 예외적으로 긴 답변: 3500 토큰 근처

과하지 않은 이유:
  ✅ 너무 길면 사용자 피로도 증가
  ✅ 토큰 비용 증가 (입력 <출력이지만)
  ✅ SSE 스트리밍도 2-3초 범위 유지
```

---

## ⚙️ Application Configuration

### `application.yml`에서 설정

```yaml
ai:
  google:
    chat:
      model-name: "gemini-2.0-flash"     # ← 변경 가능
    api-key: "${GOOGLE_API_KEY}"         # 환경변수
    
debug:
  ai-prompt: false                       # true면 프롬프트 로그 출력
  ai-response: false                     # true면 응답 로그 출력
```

### 모델 변경 시 고려사항

#### 예: gemini-2.0-flash → gemini-1.5-pro로 변경

```yaml
변경 전:
  ai.google.chat.model-name: "gemini-2.0-flash"

변경 후:
  ai.google.chat.model-name: "gemini-1.5-pro"
```

**영향**:
| 측면 | 영향 |
|------|------|
| 응답 품질 | ⬆️ (더 나음) |
| 응답 속도 | ⬇️ (더 느림) |
| 비용 | ⬆️ (더 비쌈) |
| 호환성 | ✓ (코드 변경 불필요) |

---

## 📊 토큰 사용량 분석

### 평균 한 회의 응답 구성

```
┌────────────────────────────────────────────────────┐
│            한 번의 AI 응답 토큰 구성               │
├────────────────────────────────────────────────────┤
│                                                     │
│ 1️⃣  Router 입력 (prompt)                          │
│    - 질문: 50 tokens                              │
│    - 대화이력: 200 tokens                         │
│    - 현재문서: 300 tokens                         │
│    - 시스템 지침: 600 tokens                      │
│    ---                                             │
│    소계: ~1,150 tokens                            │
│                                                     │
│ 2️⃣  Router 출력 (completion)                     │
│    - JSON 응답: 150 tokens                        │
│    ---                                             │
│    소계: ~150 tokens                              │
│                                                     │
│ 3️⃣  Main Chat 입력 (prompt)                      │
│    - 페르소나: 80 tokens                          │
│    - 사용자 정보: 200 tokens                      │
│    - RAG 컨텍스트: 1,200 tokens                   │
│    - 대화이력: 300 tokens                         │
│    - 질문: 50 tokens                              │
│    - Citation 규칙: 400 tokens                    │
│    ---                                             │
│    소계: ~2,230 tokens                            │
│                                                     │
│ 4️⃣  Main Chat 출력 (completion)                  │
│    - 사용자 응답: 800 tokens                      │
│    ---                                             │
│    소계: ~800 tokens                              │
│                                                     │
│ 5️⃣  Re-ranking (평균)                            │
│    - Prompt + completion: ~1,500 tokens           │
│    ---                                             │
│    소계: ~1,500 tokens                            │
│                                                     │
├────────────────────────────────────────────────────┤
│ 전체 합계: ~5,830 tokens / 응답                   │
│                                                     │
│ 범위: 4,700 ~ 7,200 tokens (경우에 따라)         │
└────────────────────────────────────────────────────┘
```

### 월 비용 추정

```
가정: 월 1만 응답

총 토큰:
  - Input:  5,830 * 0.5 * 10,000 = 29.15M tokens
  - Output: 5,830 * 0.5 * 10,000 = 29.15M tokens

비용 (Google 가격):
  - Input:  29.15M * ($0.075/1M) = $2.19
  - Output: 29.15M * ($0.30/1M) = $8.75
  ─────────────────────────────
  합계:                          = $10.94 / 월

연간: ~$131
```

---

## 🎛️ 하이퍼파라미터 튜닝 가이드

### 벡터 검색 임계값 (Threshold)

**현재값**: `0.65`

```
거리 < 0.65 → 포함 (관련성 높음)
거리 ≥ 0.65 → 제외 (노이즈)
```

**조정 가이드**:

| 값 | 효과 | 추천 상황 |
|-----|------|---------|
| 0.50 | ⬆️ 엄격 | 검색 너무 많은 노이즈 |
| 0.60 | 균형 | - |
| **0.65** | 현재 | ✓ |
| 0.70 | ⬇️ 관대 | 검색 결과 너무 적음 |
| 0.80 | 매우 관대 | 마지막 수단 |

### 검색 결과 개수

**현재값**:
```
임베딩 검색 후:        15개 청크/쿼리
중복제거 후:           최대 20개
재순위 후:             6개
```

**조정 전략**:

```python
# 검색 품질이 나쁠 때 → 더 많이 검색
search_limit_per_query = 15  → 20  # ⬆️
candidates_after_dedup = 20  → 30  # ⬆️
final_selected = 6           → 8   # ⬆️

# 비용 절감 원할 때 → 더 적게 검색
search_limit_per_query = 15  → 10  # ⬇️
candidates_after_dedup = 20  → 15  # ⬇️
final_selected = 6           → 4   # ⬇️
```

**영향**:
- 결과 많음 → 정확도 ⬆️, 비용 ⬆️
- 결과 적음 → 정확도 ⬇️, 비용 ⬇️

### Temperature 튜닝

**현재값**: `0.7`

```
상황: 일반 대화 + 정보성
선택: 0.7 (자연스럽고 일관됨)
```

**조정 사례**:

```yaml
# Case 1: 딱딱한 답변 받음
온도 설정: 0.7 → 0.8 또는 0.9
장점: 더 자연스러워짐
단점: 약간 부정확할 수 있음

# Case 2: 똑같은 답만 나옴
온도 설정: 0.7 → 0.5
장점: 일관성 증가
단점: 덜 창의적

# Case 3: 환각(거짓) 답변 증가
온도 설정: 0.7 → 0.3
장점: 더 보수적
단점: 너무 딱딱함
```

### Max Tokens 조정

**현재값**: `4096`

```
최적화 시나리오:

시나리오 1: 응답 길이 제한 필요
  max_tokens: 4096 → 2048
  효과: 응답 2배 빠름, 비용 절반
  주의: 긴 질문은 답변 찬림

시나리오 2: 자세한 답변 원함
  max_tokens: 4096 → 8192
  효과: 더 상세한 설명
  주의: 비용 2배, 응답 시간 증가
```

---

## ✅ 검사 목록: 모델 설정 확인

배포 전 확인 항목:

```
[ ] application.yml에서 ai.google.chat.model-name 확인
[ ] API Key가 환경변수로 설정되었는지 확인
[ ] 파일럿 테스트에서 응답 품질 확인
[ ] 레이턴시 측정 (4초 이내인지)
[ ] 토큰 사용량 로깅 확인 (AiGenerationLog)
[ ] temperature, max_tokens 등 기본값 확인
[ ] 모델 변경 시 프롬프트 호환성 확인
```

---

## 📈 성능 모니터링

### 수집할 메트릭

```
매주 집계:

1. 평균 응답 시간 (ms)
   목표: 4,000ms 이하

2. 평균 토큰/응답
   목표: 5,000-7,000 tokens

3. 월 토큰 사용량
   목표: 50M tokens 이하

4. 사용자 만족도 (평가)
   목표: 60% 이상 👍

5. 환각 빈도
   목표: 1% 미만
```

### 모니터링 SQL

```sql
-- 지난 7일간 평균 레이턴시
SELECT 
  DATE(created_at) as date,
  AVG(latency) as avg_latency,
  COUNT(*) as response_count
FROM ai_generation_log
WHERE created_at >= NOW() - INTERVAL 7 DAY
  AND task_type = 'CHAT'
GROUP BY DATE(created_at)
ORDER BY date DESC;

-- 토큰 사용량 추세
SELECT 
  DATE(created_at) as date,
  SUM(prompt_tokens + completion_tokens) as total_tokens
FROM ai_generation_log
WHERE created_at >= NOW() - INTERVAL 30 DAY
GROUP BY DATE(created_at)
ORDER BY date DESC;

-- 평가 분포
SELECT 
  is_liked,
  COUNT(*) as count
FROM ai_evaluation
WHERE created_at >= NOW() - INTERVAL 30 DAY
GROUP BY is_liked;
```

---

## 🔄 모델 업그레이드 절차

### Step 1: 사전 검토
```
새 모델: gemini-1.5-pro로 변경 고려
검토 포인트:
  ✓ 응답 품질이 정말 나아졌나?
  ✓ 비용이 몇 배 증가하나?
  ✓ 응답 속도는 얼마나 느려지나?
  ✓ 호환성 이슈는 없나?
```

### Step 2: 파일럿 테스트
```
1. Staging 환경에 배포
2. 10명 베타 사용자 대상 테스트
3. 1주일 모니터링
4. 품질, 속도, 비용 비교
```

### Step 3: 점진적 롤아웃
```
Day 1: 5% 트래픽
Day 2-3: 25% 트래픽
Day 4-5: 50% 트래픽
Day 6-7: 100% 트래픽

각 단계에서 에러율, 응답 시간, 비용 모니터링
```

### Step 4: 롤백 계획
```
롤백 트리거:
  - 에러율 > 1%
  - 응답 시간 > 6초
  - 만족도 < 50%
  - 비용 2배 이상

즉시 이전 모델로 롤백
```

---

## 🎓 다음 학습

더 깊이 있는 이해:

1. **라우팅 프롬프트** → [03_Prompting-Strategy.md](03_Prompting-Strategy.md)
2. **검색 알고리즘** → [04_Retrieval-And-Ranking.md](04_Retrieval-And-Ranking.md)
3. **메트릭 분석** → [06_Evaluation-And-Logging.md](06_Evaluation-And-Logging.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
