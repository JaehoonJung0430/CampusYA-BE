# 01. 파이프라인 아키텍처 (Pipeline Architecture)

**목적**: 5단계 AI 응답 파이프라인의 상세 분석  
**읽는 시간**: ~10분

---

## 🎯 파이프라인 5단계 개요

```
┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
┃                    STAGE 1: ROUTING                       ┃
┃  입력: 질문, 대화이력, 현재 문서  →  출력: 라우팅 결정   ┃
┣━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┫
┃  모델: gemini-2.0-flash-lite                             ┃
┃  판정사항:                                                 ┃
┃    - needsSearch: 검색 필요 여부                           ┃
┃    - intents: 검색 타입 (NOTICE, POST, PETITION, CHAT)  ┃
┃    - searchQueries: 임베딩할 검색 쿼리들 (1-3개)          ┃
┃    - strategy: 검색 전략 (ACCURACY, RECENCY, POPULAR)   ┃
┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
              │
              ├─→ [needsSearch=false] → 정보제공X, STAGE 5로
              │
              └─→ [needsSearch=true] → 다음 단계로
                                        │
        ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
        ┃
        ▼
┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
┃               STAGE 2: RETRIEVAL                           ┃
┃ 입력: searchQueries → 임베딩 → 벡터 검색 → 상위 15개 청크 ┃
┣━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┫
┃ 임베딩 모델: gemini-embedding-001                         ┃
┃ 과정:                                                      ┃
┃   1. 각 searchQuery를 768차원 벡터로 변환              ┃
┃   2. Vector DB에서 각 쿼리별로 top 15 검색            ┃
┃   3. 중복 제거 & 유사도 필터링 (threshold=0.65)      ┃
┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
              │
              ▼
┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
┃             STAGE 3: RE-RANKING                           ┃
┃   입력: 후보 20개 → LLM 재평가 → 최종 선택 (상위 6개)   ┃
┣━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┫
┃ 모델: gemini-2.0-flash-lite                              ┃
┃ 과정:                                                      ┃
┃   - 사용자 질문 + 대화이력을 고려해서 관련성 재평가       ┃
┃   - 벡터 유사도만으로 놓친 미묘한 관련성 포착           ┃
┃   - 최종 6개 선택                                        ┃
┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
              │
              ▼
┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
┃         STAGE 4: CONTEXT ASSEMBLY                         ┃
┃  입력: 재순위된 청크 6개 → 메타데이터 추가 → 최종 컨텍스트┃
┣━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┫
┃ 과정:                                                      ┃
┃   1. 각 청크의 sourceId로 원본 문서 조회                 ┃
┃   2. 제목, 링크, 발행일, 조회수 등 메타데이터 추가      ┃
┃   3. targetId 정규화 (1, 2, 3, ...)                    ┃
┃   4. 최종 컨텍스트 문자열 조립                           ┃
┃   5. JSON 형식의 소스 배열 생성 (클라이언트 표시용)    ┃
┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
              │
              ▼
┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
┃           STAGE 5: GENERATION (SSE 스트리밍)              ┃
┃  입력: 최종 프롬프트 → LLM 생성 → 실시간 토큰 전송      ┃
┣━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┫
┃ 모델: mainModelName (설정, 보통 gemini-2.0-flash)      ┃
┃ 과정:                                                      ┃
┃   1. 프롬프트 최종 조립:                                 ┃
┃      - 페르소나                                           ┃
┃      - 사용자 맥락 (학업 정보)                          ┃
┃      - RAG 결과 (또는 파일렛)                           ┃
┃      - 대화 이력                                         ┃
┃      - 질문                                              ┃
┃   2. streaming API 호출                                 ┃
┃   3. 토큰을 SSE 이벤트로 전송                           ┃
┃   4. 메타데이터 (messageId, sources) 전송               ┃
┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛
              │
              ▼
        [클라이언트 수신]
        응답 스트리밍 + 출처 정보
```

---

## 📊 각 단계의 상세 분석

### STAGE 1: ROUTING (라우팅)

#### 목적
사용자의 질문을 분석하여:
1. 검색이 필요한지 판단
2. 어떤 타입의 문서를 검색할지 정하기
3. 어떤 검색 쿼리로 검색할지 결정

#### 입력

```
1. 사용자 질문 (question)
   예: "UI 설계 과목 좋은가요?"

2. 대화 이력 (history) - 선택사항
   예: "T1. 학생: '데이터베이스 과목 추천해줄래?'
        T1. AI: '(해당 과목 정보)'"

3. 현재 문서 (currentContext) - 선택사항  
   예: "데이터베이스 강의 공지사항 본문"
```

#### 로직 (STEP BY STEP)

```python
# STEP 1: needsSearch 판정
def should_search(question, history, currentContext):
    # FALSE 조건:
    # - 순수 대화 ("안녕", "감사해")
    # - 현재 문서 요약만 원함 ("이 글 정리해줘")
    # - 일반 지식으로 충분 ("3+3은?")
    
    # TRUE 조건:
    # - 학교 규정, 일정, 자격요건 등 팩트 정보 필요
    # - 레퍼런스가 필요한 답변 (출처 필요)
    
    if is_conversational(question):
        return False
    if asks_to_summarize_current_document(question):
        return False
    if is_general_knowledge(question):
        return False
    return True

# STEP 2: intents (검색 타입) 결정
def determine_intents(question, history):
    intents = []
    
    # 규칙 1: 명시적 언급
    if "공지" in question:
        intents.append(NOTICE)
    if "청원" in question:
        intents.append(PETITION)
    
    # 규칙 2: 질문 유형별
    if is_complaint(question):
        intents = [PETITION, POST]
    elif is_deadline_or_schedule(question):
        intents = [NOTICE, POST]
    elif is_experience_based(question):  # "어때?", "처음?", "후기"
        intents = [POST]
    else:
        intents = [POST]  # 기본값
    
    return intents

# STEP 3: searchQueries 생성 (⭐ 중요)
def generate_search_queries(question, history, intents):
    queries = []
    
    # 예시 1: "장학금 신청은 언제까지?"
    # → ["교내 장학금 신청 마감일", "국가 장학금 신청 기간"]
    
    # 핵심: 자연스러운 문장, 1-3개, 액션 동사 제거
    # 나쁜 예: ["장학금", "신청"] (분리된 키워드)
    # 좋은 예: ["장학금 신청 자격", "신청 마감 요구사항"]
    
    queries = llm_generate(question, history, template)
    return queries[:3]  # 최대 3개

# STEP 4: strategy 결정
def determine_strategy(question, intents):
    if "최신" in question or "최근" in question:
        return RECENCY
    elif "인기" in question or "유명" in question:
        return POPULAR
    else:
        return ACCURACY  # 기본값
```

#### 출력 (JSON)

```json
{
  "intents": ["NOTICE", "POST"],
  "searchQueries": [
    "장학금 신청 자격 요건",
    "장학금 신청 기간 마감일"
  ],
  "strategy": "ACCURACY",
  "needsSearch": true,
  "reasoning": "사용자가 학교 규정 정보(장학금 신청 자격)를 요청했으므로 DB 검색 필요"
}
```

#### 코드 위치
```
LlmRouter.java → classify() 메서드
```

---

### STAGE 2: RETRIEVAL (검색)

#### 목적
Router가 생성한 검색 쿼리들을 벡터 DB에서 검색하여 관련 청크들을 수집

#### 입력

```
1. searchQueries: ["장학금 신청 자격 요건", "장학금 신청 기간 마감일"]
2. intents: [NOTICE, POST]  
3. scope: 사용자가 접근 가능한 캠퍼스들
   - noticeScope: 학교 공지사항 (학교별)
   - communityScope: 커뮤니티 (캠퍼스별)
```

#### 과정

```
각 searchQuery에 대해 병렬로:

1️⃣ 임베딩 생성
   "장학금 신청 자격 요건" 
   → [0.123, -0.456, 0.789, ...] (768차원)

2️⃣ Vector DB 검색
   SELECT * FROM document_chunks
   WHERE source_type IN ('NOTICE', 'POST')
   AND campus_id IN (communityScope)
   ORDER BY vector_similarity(embedding, query_vector)
   LIMIT 15

3️⃣ 결과: 최대 15개 청크
   - 각 청크는 공지/게시글의 일부 텍스트
   - 유사도 거리(distance) 포함
```

#### 중복 제거 & 필터링

```python
def deduplicate_and_filter(all_chunks):
    unique = {}
    
    for chunk in all_chunks:
        # 키: sourceType + sourceId + contentHash
        key = f"{chunk.type}-{chunk.id}-{hash(chunk.content)}"
        
        # 이미 있는 청크면, 거리가 작은 것만 유지
        if key in unique:
            if chunk.distance < unique[key].distance:
                unique[key] = chunk
        else:
            unique[key] = chunk
    
    # 유사도 거리 > 0.65는 제외 (노이즈)
    filtered = [c for c in unique.values() if c.distance < 0.65]
    
    # 거리 기준 정렬, 상위 20개
    return sorted(filtered, key=lambda x: x.distance)[:20]
```

#### 출력

```
20개 청크들 (재순위 입력용):

[
  {
    "sourceType": "NOTICE",
    "sourceId": 42,
    "content": "2026학년도 교내 장학금은 GPA 3.0 이상, ...",
    "distance": 0.15
  },
  {
    "sourceType": "NOTICE", 
    "sourceId": 43,
    "content": "국가 장학금 신청은 5월 30일까지이며, ...",
    "distance": 0.18
  },
  ...
]
```

#### 코드 위치
```
AiServiceImpl.java → smartRetrieve() 메서드
DocumentChunkRepository.java → findByVectorSimilarity()
```

---

### STAGE 3: RE-RANKING (재순위)

#### 목적
검색 결과 20개 중 **LLM이 직접** 평가하여 가장 관련성 높은 6개만 선택

#### 입력

```
1. 사용자 질문
2. 대화 이력
3. 후보 청크 20개 (번호 매김: 0~19)
```

#### 프롬프트 구조

```
You are an expert Re-ranking Agent. 
Rate the relevance of each candidate chunk to the user's question.

[Conversation History]
사용자: "UI 설계 강좌 후기 알려줘"
AI: "(해당 강좌 정보)"

[User Question]
이 과목 수강생들의 평점은?

[Candidate Chunks]
[ID: 0] "UI 설계는 교수님께서 매우...(후기 관련)"  
[ID: 1] "데이터베이스는 어렵지만부터...(무관)"
[ID: 2] "UI 설계 평가 4.5/5.0 난이도...(매우 관련)"
...

[Task]
Return ONLY comma-separated IDs of most relevant chunks, 
in descending order. Max 6 IDs.
Example: 2,0,5,1
```

#### 과정

```
입력 → LLM 평가 → 출력: "2,0,5,1"
        (유사도 벡터만이 아니라 
         문맥을 고려한 재평가)
```

#### 최적화

```python
def rerank(question, history, candidates):
    # 최적화 1: 3개 이하면 그냥 반환 (LLM 호출 비용 아낌)
    if len(candidates) <= 3:
        return candidates
    
    # 최적화 2: 프롬프트 크기 제한
    #  - 대화이력 있으면 포함, 없으면 스킵
    #  - 후보는 최대 20개까지만
    
    # LLM 호출
    response = llm_rerank(prompt)
    
    # 파싱 후 상위 6개 반환
    top_6 = parse_and_validate(response, candidates)
    return top_6
```

#### 출력

```
최종 선택된 6개 청크 (원래 정렬 유지):

[
  ChunkSearchResult(sourceId=42, content="2026학년도 교내...", distance=0.15),
  ChunkSearchResult(sourceId=99, content="UI 설계 수강후기...", distance=0.22),
  ...
]
```

#### 코드 위치
```
AiServiceImpl.java → reRankChunks() 메서드
```

---

### STAGE 4: CONTEXT ASSEMBLY (컨텍스트 조립)

#### 목적
재순위된 청크들에 메타데이터를 추가하고 최종 답변 생성용 프롬프트 컨텍스트 구성

#### 입력

```
재순위된 6개 청크들:
- sourceId, content만 있음
```

#### 과정

```python
def bind_metadata_to_chunks(chunks):
    results = []
    
    for chunk in chunks:
        source_id = chunk.sourceId
        source_type = chunk.sourceType
        
        # 1️⃣ 원본 문서 조회 (NOTICE/POST/PETITION repository)
        if source_type == "NOTICE":
            doc = noticeRepository.findById(source_id)
            title = doc.title
            url = doc.originalUrl
            meta_info = f"{doc.createdAt.toLocalDate()} | {doc.category}"
        elif source_type == "POST":
            doc = postRepository.findById(source_id)
            title = doc.title
            url = "(없음)"
            meta_info = f"{doc.createdAt.toLocalDate()} | 좋아요 {doc.likeCount}"
        elif source_type == "PETITION":
            doc = petitionRepository.findById(source_id)
            title = doc.title
            url = "(없음)"
            meta_info = f"{doc.createdAt.toLocalDate()} | 서명 {doc.signatureCount}"
        
        # 2️⃣ 정규화된 ID 할당 (1, 2, 3, ...)
        normalized_id = len(results) + 1
        
        # 3️⃣ AiSourceDto 생성
        source_dto = AiSourceDto(
            sourceType=source_type,
            targetId=normalized_id,      # ← Citation에 사용될 ID
            title=title,
            content=chunk.content,
            originalUrl=url,
            metaInfo=meta_info
        )
        
        results.append(source_dto)
    
    return results
```

#### 컨텍스트 문자열 생성

```
[검색된 자료]

[NOTICE] 2026학년도 교내 장학금 안내
- 내용: 2026학년도 교내 장학금은 GPA 3.0 이상, ...
- 정보: 2026-04-01 | 공지
- 링크: https://...

[POST] UI 디자인 강의 수강 후기
- 내용: 교수님 강의 매우 좋습니다. 과제는 부담스럽지만 ...
- 정보: 2026-03-15 | 좋아요 45
- 링크: (없음)

...
```

#### 출력

```
RetrievedContext {
  contextString: "[검색된 자료]\n...",
  sources: [
    { sourceType: NOTICE, targetId: 1, title: "...", ... },
    { sourceType: POST, targetId: 2, title: "...", ... },
    ...
  ]
}
```

#### 코드 위치
```
AiServiceImpl.java → bindMetadataToChunks() 메서드
```

---

### STAGE 5: GENERATION (생성 + 스트리밍)

#### 목적
최종 프롬프트를 구성하고 LLM에서 실시간으로 응답 생성

#### 프롬프트 구조

```
[페르소나 섹션]
너의 이름은 '캠핑이'이고, '친구 같은' 말투를 사용하는
'밝고 긍정적인' 캐릭터야. 너는 OOO 대학교의 
AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게
정보를 제공해야 해.

[사용자 정보]
- 이름: 김학생
- 소속: OOO 대학교 공과대학  
- 신분: 2학년
- [학업 성취도]
  - 총 평점: 3.85 / 4.5
  - 전공 평점: 3.90 / 4.5
  - 총 이수학점: 42 / 130
  - ...

[참고 자료] (3가지 경우)
경우 1: 사용자가 현재 문서 보고 있음
  → "현재 보고 있는 문서 최우선 참고"

경우 2: 검색 결과 있음
  → "[검색된 자료]\n..." 
  → "이 자료에 기반해서 답변하되, 부족하면 지식 활용"

경우 3: 검색 결과 없음  
  → "[시스템 알림] DB 검색했으나 관련 자료 없음"
  → "너의 사전지식으로 최대한 자세히 답변해"

[이전 대화 기록]
T1. 학생: "UI 설계 과목 좋아?"
    AI: "(답변)"

T2. 학생: "이 과목 평점은?"
    AI: "(답변)"

[질문]
이 과목 수강생들 평균 평점은?

[규칙 (매우 중요)]
1. Citation: 검색 자료 인용 시 <cite>번호</cite> 태그
   - 절대 금지: 없는 번호 사용 (환각)
   - 예: "GPA 3.0 이상인 학생들이 대상입니다. <cite>1</cite>"

2. 개인화: 부족한 정보 있으면 마지막에 
   "좌측 상단 메뉴 → 학업 프로필 등록"하라고 안내
```

#### SSE 스트리밍

```
클라이언트측 SSE 연결 수신:

① sources 이벤트
   data: [{"sourceType":"NOTICE","targetId":1,"title":"..."}]

② message 이벤트 (토큰별로 실시간 전송)
   data: "GPA"
   data: " 3.0"
   data: " 이상인"
   ...

③ metadata 이벤트 (응답 완료 후)
   data: {"chatRoomId":123,"messageId":456}
```

#### 코드 위치
```
AiServiceImpl.java → streamChat() 메서드
            → buildFinalPrompt() 메서드
```

---

## 📊 파이프라인 상호작용도

```
                ┌─────────────────────┐
                │   사용자 질문        │
                └──────────┬──────────┘
                           │
                    ┌──────▼───────┐
                    │  STAGE 1:   │
                    │  ROUTING    │
                    └──────┬───────┘
                           │
          ┌────────────────┼────────────────┐
          │                                  │
    [needsSearch=true]              [needsSearch=false]
          │                                  │
          ▼                                  │
    ┌──────────────┐                        │
    │  STAGE 2:   │                        │
    │ RETRIEVAL   │                        │
    └──────┬──────┘                        │
           │                                │
           ▼                                │
    ┌──────────────┐                       │
    │  STAGE 3:   │                       │
    │ RE-RANKING  │                       │
    └──────┬──────┘                       │
           │                               │
           ▼                               │
    ┌──────────────────┐                  │
    │ STAGE 4: CONTEXT │                  │
    │   ASSEMBLY      │                  │
    └──────┬──────────┘                   │
           │                               │
           └───────────┬───────────────────┘
                       │
                       ▼
            ┌──────────────────────┐
            │  STAGE 5:            │
            │  GENERATION+STREAMING│
            └──────┬───────────────┘
                   │
                   ▼
         ┌──────────────────────┐
         │   응답 + 메타데이터   │
         │   (SSE 스트리밍)      │
         └──────────────────────┘
```

---

## ⏱️ 레이턴시 분석

| 단계 | 최소(ms) | 최대(ms) | 평균(ms) | 병목 가능성 |
|------|----------|----------|---------|-----------|
| Router | 80 | 300 | 150 | 낮음 |
| Retrieval | 100 | 600 | 300 | 중간 (DB 쿼리) |
| Re-ranking | 150 | 800 | 400 | **높음** (LLM 호출) |
| Context Assembly | 50 | 150 | 80 | 낮음 |
| Generation | 1,000 | 5,000 | 3,000 | 중간 |
| **합계** | **1,380ms** | **6,850ms** | **3,930ms** | - |

**최적화 기회**:
- Re-ranking: 재순위 생략 옵션 추가 (3개 이하 청크일 때)
- Retrieval: 병렬 임베딩으로 속도 개선
- Generation: 다이내믹 token limit 조정

---

## 🔀 조건부 흐름

### Flow #1: 문서를 보고 있는 상태

```
사용자가 "공지사항 화면"에서 질문
  ↓
currentContext = 현재 공지사항 전문 (router에 제공)
  ↓
[Router 판정]
needsSearch=false → 바로 GENERATION으로 (현재 문서 기반 답변)
needsearch=true → 전체 파이프라인 (검색 + 생성)
  ↓
[Generation]
"사용자가 현재 보고 있는 문서"를 최우선으로 참고
```

### Flow #2: 복잡한 다중 쿼리

```
사용자: "UI 설계는 어렵고 장학금이 별로인데, 이 과목 들어도 괜찮을까?"
  ↓
[Router]
searchQueries: [
  "UI 설계 난이도 평가",
  "장학금 감액 이유",
  "UI 과목 후기"
]
  ↓
각 쿼리별로 병렬 임베딩 + 검색
  ↓
20개 후보 통합 + 재순위
```

### Flow #3: 강제 검색

```
API 호출 시 forceSearch=true
  ↓
[Router 스킵]
→ Router 로직 안함, 바로 RETRIEVAL
→ intent = [NOTICE, POST, PETITION]
→ searchQuery = [사용자 질문 그대로]
```

---

## 💾 데이터 저장 타이밍

```
① 사용자 메시지 저장
   → streamChat() 시작 시 즉시 저장 (transactional)
   
② ASSISTANT 메시지 저장  
   → 스트리밍 완료 후 새 트랜잭션으로 저장
   
③ 로그 저장
   → 각 단계 완료 후 즉시 저장
      - Router 로그
      - 검색 로그
      - 재순위 로그
      - 생성 로그
```

---

## 🎓 다음 거절 학습

더 깊이 있는 이해:

1. **모델들의 상세 설정** → [02_Models-And-Configs.md](02_Models-And-Configs.md)
2. **Router 프롬프트 디테일** → [03_Prompting-Strategy.md](03_Prompting-Strategy.md)
3. **검색 알고리즘** → [04_Retrieval-And-Ranking.md](04_Retrieval-And-Ranking.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
