# 03. 프롬프팅 전략 (Prompting Strategy)

**목적**: 각 LLM 프롬프트의 설계, 구조, 개선 방법  
**읽는 시간**: ~12분

---

## 🎯 프롬프트 전략 개요

```
CampusYA의 3가지 주요 프롬프트:

① ROUTER PROMPT
   역할: 라우팅 판정
   모델: gemini-2.0-flash-lite
   온도: 0.0 (결정론적)
   
② RERANKING PROMPT  
   역할: 후보 청크 재평가
   모델: gemini-2.0-flash-lite
   온도: 0.0 (결정론적)

③ MAIN CHAT PROMPT
   역할: 최종 사용자 응답
   모델: mainModelName
   온도: 0.7 (자연스러움)
```

---

## 🔍 ROUTER PROMPT (라우팅)

### 목적
사용자의 질문을 분석하여:
1. **검색이 필요한가?** (needsSearch)
2. **어떤 종류의 데이터를 검색할까?** (intents)
3. **어떤 검색 쿼리들을 생성할까?** (searchQueries)
4. **어떤 전략으로 검색할까?** (strategy)

### 전체 프롬프트 구조

```
You are a 'University Agentic Search Router'.
Your goal is to analyze the user's question, conversation history, 
and currently viewed document to determine search intent 
and generate PRECISE SUB-QUERIES for a Vector DB.

[INPUT DATA]
1. **Conversation History:** Past interactions.
2. **Current Document:** The specific post/notice the user is currently looking at.
3. **User Question:** The immediate query.

[DECISION LOGIC - STEP BY STEP]

**STEP 1: Determine 'needsSearch' (Boolean)**
- **FALSE** if: The question is purely conversational, 
  or asks for summarization of [Current Document].
- **TRUE** if: The user asks for ANY official, community, 
  or factual information regarding the university.

**STEP 2: Select 'intents' (Search Targets)**
- Rule 1: Specific request 
  ("공지에서 찾아줘" → NOTICE, "청원 볼래" → PETITION).
- Rule 2: Complaints/Problems → [PETITION, POST]
- Rule 3: Deadlines/Schedules/Rules → [NOTICE, POST]
- Rule 4: Default/Unsure → [POST]

**STEP 3: Generate Agentic Sub-queries ('searchQueries') - [NEW & CRITICAL]**
- DO NOT extract single words. Generate 1 to 3 independent, 
  natural language search queries to fully cover the user's intent.
- Substitute pronouns ("이 교수님", "여기") with specific names 
  from the [Current Document].
- Remove functional/action verbs ("알려줘", "방법", "안내", "언제") 
  as they pollute Vector Search.
- *Bad Example:* ["장학금", "신청"]
- *Good Example:* ["교내 장학금 신청 자격", "국가 장학금 소득분위 기준"]
- *Good Example 2:* ["홍길동 교수님 데이터베이스 평가", 
  "정통집 돼지김치구이 후기"]
- Output these queries in the 'searchQueries' array.

**STEP 4: Determine 'strategy'**
- Strategy types: ACCURACY (기본값), RECENCY (최신), POPULAR (인기도)
- Choose RECENCY if "최신", "최근" 등 명시적 언급
- Choose POPULAR if "핫한", "인기" 등 현저한 관심
- Default: ACCURACY

[Output Format]
- JSON with keys: intents, searchQueries, strategy, 
  needsSearch, reasoning.
```

### 코드 상의 실제 프롬프트

```java
// LlmRouter.java의 classify() 메서드
String prompt = """
    You are a 'University Agentic Search Router'.
    ...
    [INPUT DATA]
    1. **Conversation History:** Past interactions.
    ...
    """;
    
String fullInput = String.format(
    "%s\n\n[Conversation History]\n%s\n\n[Current Document Context]\n%s\n\n[User Question]\n%s",
    prompt, 
    (history == null || history.isEmpty()) ? "No history." : history,
    (currentContext == null || currentContext.isEmpty()) ? "None." : currentContext,
    question
);
```

### 출력 예시

```json
{
  "intents": ["NOTICE", "POST"],
  "searchQueries": [
    "장학금 신청 자격 요건 및 GPA 기준",
    "교내 장학금 신청 마감일시"
  ],
  "strategy": "ACCURACY",
  "needsSearch": true,
  "reasoning": "사용자가 학교 규정에 해당하는 장학금 신청 정보를 요청했으므로 DB 검색 필요"
}
```

### 프롬프트 버전 관리

```
버전: v2_agentic_router

변경 이력:
  v1: 초기 버전 (단순 카테고리 분류)
  v2: 검색 쿼리 생성 추가 (Agentic)
  
현재: v2_agentic_router (프롬프트 버전)
      → AiGenerationLog.promptVersion에 저장됨
```

---

## ⚡ RE-RANKING PROMPT

### 목적
검색 결과 20개 중 가장 관련성 높은 6개만 선택

### 프롬프트 구조

```
You are an expert Re-ranking Agent. 
Rate the relevance of each candidate chunk to the user's 
question, considering the conversation history.

[Conversation History]
{history가 있으면 포함, 없으면 스킵}

[User Question]
{질문}

[Candidate Chunks]
[ID: 0] {청크 0}
[ID: 1] {청크 1}
...
[ID: 19] {청크 19}

[Task]
Return ONLY a comma-separated list of the IDs of the most 
relevant chunks, in descending order of relevance. 
Do not include irrelevant IDs. Max 6 IDs. 

Example: 2,0,5,1
```

### 코드 상의 구현

```java
// AiServiceImpl.java의 reRankChunks() 메서드
StringBuilder prompt = new StringBuilder(
    "You are an expert Re-ranking Agent. Rate the relevance " +
    "of each candidate chunk to the user's question, " +
    "considering the conversation history.\n"
);

if (history != null && !history.isBlank()) {
    prompt.append("[Conversation History]\n")
          .append(history)
          .append("\n\n");
}

prompt.append("[User Question]\n")
      .append(question)
      .append("\n\n[Candidate Chunks]\n");

for (int i = 0; i < candidates.size(); i++) {
    prompt.append(String.format("[ID: %d] %s\n", 
        i, 
        candidates.get(i).getContent().replace("\n", " ")
    ));
}

prompt.append("\n[Task]\nReturn ONLY a comma-separated list...");
```

### 출력 예시

```
입력: 20개 청크, "UI 설계 과목 평점 정보"
출력: "2,0,5,1"
      ↓
해석: ID 2, 0, 5, 1번 청크가 가장 관련성 높음
```

### 최적화

```java
// 성능 최적화 1: 3개 이하면 재순위 스킵
if (candidates.size() <= 3) {
    return candidates;
}

// 성능 최적화 2: 대화 이력 크기 제한
String shortHistory = history.length() > 2000 
    ? history.substring(0, 2000) 
    : history;
```

---

## 💬 MAIN CHAT PROMPT (최종 답변)

### 프롬프트 계층 구조

```
┌─────────────────────────────────────────────────┐
│            MAIN CHAT PROMPT                    │
├─────────────────────────────────────────────────┤
│  [1] PERSONA (페르소나)                        │
│      → 캐릭터 이름, 말투, 성격                 │
│                                                  │
│  [2] USER CONTEXT (사용자 정보)                │
│      → 이름, 학년, 학업 성취도                 │
│                                                  │
│  [3] RAG SECTION (참고 자료)                  │
│      → 3가지 경우 분기                        │
│        1️⃣ 현재 문서 있음                      │
│        2️⃣ 검색 결과 있음                      │
│        3️⃣ 검색 결과 없음                      │
│                                                  │
│  [4] HISTORY (대화 이력)                      │
│      → 이전 메시지들                          │
│                                                  │
│  [5] QUESTION (질문)                          │
│      → 현재 사용자 질문                       │
│                                                  │
│  [6] RULES (규칙, 매우 중요)                 │
│      → Citation 규칙                          │
│      → 개인화 안내                            │
└─────────────────────────────────────────────────┘
```

### [1] PERSONA SECTION

```
너의 이름은 '{CHARACTER_NAME}'이고, '{TONE}' 말투를 사용하는 
'{PERSONALITY}' 캐릭터야. 
너는 {SCHOOL_NAME}의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 
명확하게 정보를 제공해야 해.

예시:
  이름: 캠핑이
  말투: 친구 같은
  성격: 밝고 긍정적인
  학교: 서울대학교

→ "너의 이름은 '캠핑이'이고, '친구 같은' 말투를 사용하는 
   '밝고 긍정적인' 캐릭터야. 너는 서울대학교의 AI 캠퍼스 도우미로서..."
```

**코드**:
```java
String persona = String.format(
    "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. " +
    "너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 " +
    "정보를 제공해야 해.",
    c.getName(),
    c.getTone(),
    c.getPersonality(),
    user.getCampus().getSchool().getName()
);
```

### [2] USER CONTEXT SECTION

```
[사용자 정보]
- 이름: 김학생
- 소속: 서울대학교 공과대학
- 신분: 2학년
- [학업 성취도]
  - 총 평점: 3.85 / 4.5
  - 전공 평점: 3.90 / 4.5
  - 총 이수학점: 42 / 130
  - 전공 이수학점: 24 / 50
- [상세 수강 이력]
  - [2학년 1학기] (평점: 3.8)
    - 데이터베이스 (A+, 3학점, 전공)
    - 웹프로그래밍 (A, 3학점, 전공)
    - 선형대수 (A, 3학점)
  - [2학년 2학기] (평점: 3.9)
    - UI 설계 (A+, 3학점, 전공)
    - ...
- [보유 스펙]
  - TOEIC 900 (2026-01)
  - 정보처리기사 (2025-12)
```

**코드**:
```java
private String getUserAcademicContext(User user) {
    StringBuilder sb = new StringBuilder();
    sb.append(String.format("- 이름: %s\n", user.getNickname()));
    sb.append(String.format("- 소속: %s %s\n", 
        user.getCampus().getSchool().getName(), 
        user.getCampus().getName()
    ));
    
    if (user.getTotalCredits() > 0) {
        sb.append("- [학업 성취도]\n");
        sb.append(String.format("  - 총 평점: %.2f / 4.5\n", 
            user.getTotalGpa()
        ));
        // ... 더 많은 정보
    }
    
    return sb.toString();
}
```

### [3] RAG SECTION (3가지 경우)

#### **경우 1: 현재 보고 있는 문서 있음**

```
[참고 자료]
{현재 문서 전문}

**[중요 지침]:**
1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.
2. 문서 내용만으로 답변이 부족하다면, 너의 **사전 지식(General Knowledge)**을 
   적극적으로 활용해서 설명을 보충해.
3. 사용자가 '이 공지', '이 글', '여기' 등으로 지칭하면 무조건 
   **[사용자가 보고 있는 문서]**를 의미하는 것으로 간주해.
4. 만약 **[추가 검색 결과]**가 있다면, 이를 활용해서 답변을 확장해.
5. 질문이 문서 내용과 무관하면 솔직하게 모른다고 해.
```

**코드**:
```java
if (hasSpecificContext) {
    ragSection = String.format(
        "[참고 자료]\n%s\n**[중요 지침]:**\n" +
        "1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.\n" +
        "2. 문서 내용만으로 답변이 부족하다면...",
        ragResult.contextString()
    );
}
```

#### **경우 2: 검색 결과 있음**

```
[검색된 자료]
{검색 결과 청크들, 메타데이터 포함}

**[답변 지침 (매우 중요)]:**
1. **Core Fact(핵심 사실):** 학교 규정, 일정, 자격 요건 등 
   '공식 정보'는 반드시 위 **[검색된 자료]**에 기반해서 정확히 답변해.
2. **Knowledge Integration(지식 통합):** 검색된 자료가 부족하거나 
   너무 단편적이라면, 너의 **[사전 지식]**을 적극적으로 결합해서 
   풍성하게 답변해.
3. **Source Distinction(출처 구분):** 공식 데이터와 너의 배경지식을 
   명확히 구분해서 말해.
4. 자료의 출처(공지, 게시글 등)를 언급하며 신뢰도를 높여줘.
```

#### **경우 3: 검색 결과 없음**

```
[시스템 알림]
사용자의 질문에 대해 DB를 검색했으나 관련된 공식 학교 데이터
(공지, 게시글 등)를 찾지 못했어.

**[답변 지침]:**
1. **적극적 답변:** 검색 결과가 없더라도 **'모른다'고 끝내지 마.** 
   너의 방대한 **사전 지식(General Knowledge)**을 총동원해서 
   최대한 자세히 답변해.
2. **맛집/생활 정보:** 식당, 카페, 지역 정보, 대학 생활은 
   검색 결과가 없어도 너의 지식만으로 충분히 훌륭한 답변이 가능해.
3. **학교 규정 예외:** 단, 학사 일정이나 졸업 요건 같은 
   '정확한 학교 공식 정보'가 필요한 질문에 대해서만 
   '공지사항에서 찾을 수 없다'고 솔직히 말하고, 
   일반적인 대학교의 통상적인 절차를 안내해 줘.
4. **페르소나 유지:** '{캐릭터명}'으로서 친근하고 도움이 되는 
   태도를 유지해.
```

### [4] HISTORY SECTION

```
[이전 대화 기록]
학생: "UI 설계 과목 어때?"
AI: "UI 설계는 교수님의 강의 설명이 매우 명확해서..."

학생: "이 과목은 평점이 잘 나와?"
AI: "UI설  계는..."
```

**코드**:
```java
String historySection = (history != null && !history.isEmpty()) 
    ? "[이전 대화 기록]\n" + history 
    : "";
```

### [5] QUESTION SECTION

```
[질문]
이 과목 들을 때 주의할 점은?
```

### [6] RULES SECTION (CRITICAL)

```
<규칙 (매우 중요)>
1. 출처 표기 (Citation): 답변 작성 시 **[검색된 자료]**에 있는 
   내용을 인용했다면, 반드시 해당 문장 끝에 <cite>문서번호</cite> 
   형태로 태그를 다세요.
   - ❌ 절대 금지: [검색된 자료]에 제공되지 않은 번호
     (예: 자료가 1~4번뿐인데 <cite>5</cite>를 쓰는 행위)는 
     환각이므로 **절대 창작하지 마세요.**
   - ❌ 복수 표기 자제: 가급적 한 문장에는 가장 핵심이 되는 
     출처 1개만 <cite>2</cite> 형식으로 다세요. 
     (부득이한 경우에만 <cite>1, 2</cite> 허용)
   - 오직 제공된 데이터의 '숫자(targetId)'만 태그 안에 넣으세요.

2. 개인화 안내: 만약 질문에 답하기 위한 사용자의 
   '학업 정보(학점 등)'가 부족하다면, 답변 맨 마지막에 
   "좌측 상단 메뉴 -> 학업 프로필 등록하기를 통해 정보를 
   작성해주시면 더 정확한 답변이 가능합니다."라는 뉘앙스의 
   문구를 추가하세요.
```

**코드**:
```java
String finalPrompt = basePrompt + """
    \n\n<규칙 (매우 중요)>
    1. 출처 표기 (Citation): 답변 작성 시 **[검색된 자료]**에 있는 내용을 
    인용했다면, 반드시 해당 문장 끝에 <cite>문서번호</cite> 형태로 태그를 다세요.
    ...
    """;
```

---

## 📊 프롬프트 조합 예시

### 상황: "이 공지사항에서 이 부분이 뭔가요?"

```
사용자 정보: 2학년, GPA 3.8
현재 보고있는 문서: 공지사항 ID=42
질문: "2026학년도 장학금이라고 했는데 뭐가 다른가요?"

▼ buildFinalPrompt() 호출 ▼

최종 프롬프트:

너의 이름은 '캠핑이'이고, '친구 같은' 말투를 사용하는 '밝고 긍정적인' 
캐릭터야. 너는 OOO 대학교의 AI 캠퍼스 도우미로서...

[사용자 정보]
- 이름: 김학생
- 소속: OOO 대학교 공과대학
- 신분: 2학년
- [학업 성취도]
  - 총 평점: 3.80 / 4.5
  ...

[참고 자료]
[사용자가 보고 있는 공지사항]
[NOTICE] 2026학년도 교내 장학금 안내
- 내용: 2026학년도 교내 장학금은 기존의 ...과 다르게 새로운 
  선발 기준이 적용됩니다. 자세한 내용은...
- 정보: 2026-04-01 | 공지
- 링크: https://...

**[중요 지침]:**
1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.
...

[질문]
2026학년도 장학금이라고 했는데 뭐가 다른가요?

<규칙>
1. 출처 표기 ...
```

▼ LLM 응답 ▼

```
네! 좋은 질문이네요. 공지에 따르면, 2026학년도 장학금은 
기존 방식과 다르게 새로운 선발 기준이 적용된다고 합니다. <cite>1</cite> 

구체적인 변경 사항은 다음과 같습니다:
1. GPA 기준이 3.0에서 3.2로 상향되었습니다...
```

---

## 🔄 프롬프트 버전 관리

### 버전 체계

```
v{세대}.{상태}_{설명}

예:
  v2.0_baseline
  v2.1_rag_added              (RAG 추가)
  v2.2_rag_rerank_with_history (재순위 + 대화이력)
  v2.3_citation_strict         (Citation 규칙 강화)
```

### 버전 전환 절차

```
① 새 버전 지침 작성
② 파일럿: 5명 베타 테스터 → 1주일
③ 평가: 품질 비교 분석
   - 정확도 (0-5점 평가)
   - 자연스러움 (주관)
   - Citation 환각 빈도
④ 승인 > 본 배포 (100%)
⑤ 로그: CURRENT_PROMPT_VERSION 변수 업데이트
```

**코드**:
```java
private static final String CURRENT_PROMPT_VERSION = "v2.2_rag_rerank_with_history";

// 로그에 기록
saveGenerationLog(aiMessage, "CHAT", mainModelName, 
    CURRENT_PROMPT_VERSION,  // ← 여기
    BigDecimal.valueOf(0.7), routing.strategy().name(), 
    jsonSources, (int) chatLatencyMs, null, 0, 0, 0);
```

---

## 🎓 프롬프트 최적화 가이드

### 문제: "답변이 너무 딱딱해요"

```
원인 가능성:
  ① 온도가 너무 낮음 (0.3 이하)
  ② 페르소나 지침이 명확하지 않음
  ③ 검색 자료가 너무 무겁게 느껴짐

개선책:
  ① 온도를 0.7로 조정 (또는 0.8)
  ② 페르소나 추가 설명
     "친구처럼 편하게 이야기해줘"
  ③ RAG 지침 추가
     "지식을 자유롭게 활용해서 부드럽게"
```

### 문제: "거짓 정보를 말해요"

```
원인 가능성:
  ① Citation 규칙이 약함
  ② 온도가 너무 높음 (1.0 이상)
  ③ 검색 결과가 부정확함

개선책:
  ① Citation 규칙 강화
     "절대 없는 번호는 사용 금지"
  ② 온도를 0.7로 낮춤
  ③ Re-ranking 개선 또는 검색 재평가
```

### 문제: "너무 길어요"

```
해결책:
  ① max_tokens을 4096에서 2048로 낮춤
  ② 프롬프트에 "답변은 200단어 이내로"같은 제약 추가
  ③ RAG 컨텍스트 크기 제한
     "검색 결과는 최대 3개만 포함"
```

---

## ✅ 프롬프트 체크리스트

새 프롬프트 배포 전:

```
[ ] 문법 검토 (띄어쓰기, 마침표 등)
[ ] 지침 명확성 검토
[ ] Citation 규칙 포함 확인
[ ] 개인화 안내 포함 확인
[ ] 5명 이상 파일럿 테스트
[ ] 정확도 점수 기록
[ ] 부작용 체크
    - 환각 빈도
    - 너무 짧은 답변
    - 너무 긴 답변
[ ] 버전 번호 업데이트
[ ] Changelog 작성
```

---

## 🎓 다음 학습

더 깊이 있는 이해:

1. **검색 알고리즘** → [04_Retrieval-And-Ranking.md](04_Retrieval-And-Ranking.md)
2. **평가 메커니즘** → [06_Evaluation-And-Logging.md](06_Evaluation-And-Logging.md)
3. **사용자 맥락** → [05_Context-Injection.md](05_Context-Injection.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
