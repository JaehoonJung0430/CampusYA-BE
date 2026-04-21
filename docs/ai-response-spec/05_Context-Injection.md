# 05. 맥락 주입 (Context Injection)

**목적**: 사용자 정보, 대화 이력, 메타데이터가 프롬프트에 어떻게 포함되는지 분석  
**읽는 시간**: ~8분

---

## 🎯 맥락의 3가지 유형

```
CampusYA 프롬프트에 주입되는 맥락:

1️⃣  사용자 맥락 (User Context)
    → 이름, 학년, 평점, 강의이력, 스펙

2️⃣  대화 맥락 (Conversation History)
    → 이전 메시지들, 멀티턴 대화 추적

3️⃣  문서 맥락 (Document Context)
    → 현재 보고 있는 공지/게시글 정보
```

---

## 👤 사용자 맥락 (User Context)

### 구조

```
[사용자 정보]
어떤 맥락이 필요한가?

✓ 기본 정보
  - 이름
  - 학년
  - 소속 캠퍼스
  - 신분 (재학 중, 졸업 등)

✓ 학업 성취도
  - 현재 GPA (총, 전공)
  - 이수 학점 (현재, 목표)
  - 졸업 요건까지 남은 학점

✓ 수강 이력
  - 학기별 강의 목록
  - 각 강의의 학점, 성적, 전공 여부

✓ 스펙
  - 자격증
  - 교외 경력/활동
```

### 데이터 소스

```
User 엔티티:
  - nickname: 학생 이름
  - grade: 학년
  - enrollment_status: 박력 상태
  - total_gpa: 총 평점
  - major_gpa: 전공 평점
  - total_credits: 이수 학점
  - required_total_credits: 졸업 요건 (총)

Semester 엔티티:
  - user
  - grade: 학년
  - term: 학기
  - semester_gpa: 해당 학기 평점
  - courses: 강의 목록

Course 엔티티:
  - name: 강의명
  - grade: 성적
  - credit: 학점
  - is_major: 전공 여부

UserSpec 엔티티:
  - name: 스펙명
  - date: 취득 날짜
```

### 코드: 맥락 생성

```java
private String getUserAcademicContext(User user) {
    StringBuilder sb = new StringBuilder();
    
    // 기본 정보
    sb.append(String.format("- 이름: %s\n", user.getNickname()));
    sb.append(String.format("- 소속: %s %s\n", 
        user.getCampus().getSchool().getName(), 
        user.getCampus().getName()
    ));
    sb.append(String.format("- 신분: %s\n", 
        getUserStatusDescription(user)
    ));
    
    // 학업 성취도
    if (user.getTotalCredits() > 0) {
        sb.append("- [학업 성취도]\n");
        sb.append(String.format("  - 총 평점: %.2f / 4.5\n", 
            user.getTotalGpa()));
        sb.append(String.format("  - 전공 평점: %.2f / 4.5\n", 
            user.getMajorGpa()));
        sb.append(String.format("  - 총 이수학점: %d / %d\n", 
            user.getTotalCredits(), 
            user.getRequiredTotalCredits()));
        sb.append(String.format("  - 전공 이수학점: %d / %d\n", 
            user.getMajorCredits(), 
            user.getRequiredMajorCredits()));
    } else {
        sb.append("- [학업 성취도]\n");
        sb.append(String.format("  - 졸업 요건(목표): 총 %d학점, 전공 %d학점\n", 
            user.getRequiredTotalCredits(), 
            user.getRequiredMajorCredits()));
        sb.append("  - (아직 등록된 수강 내역이 없습니다.)\n");
    }
    
    // 상세 수강 이력
    List<Semester> semesters = semesterRepository
        .findAllByUserWithCourses(user);
    
    boolean hasAnyCourse = semesters.stream()
        .anyMatch(s -> !s.getCourses().isEmpty());
    
    if (hasAnyCourse) {
        sb.append("- [상세 수강 이력]\n");
        for (Semester s : semesters) {
            if (s.getCourses().isEmpty()) continue;
            
            String termLabel = (s.getGrade() == 0) 
                ? "기타 학기" 
                : s.getGrade() + "학년 " + s.getTerm() + "학기";
            
            sb.append(String.format("  - [%s] (평점: %.2f)\n", 
                termLabel, s.getSemesterGpa()));
            
            for (Course c : s.getCourses()) {
                sb.append(String.format(
                    "    - %s (%s, %d학점%s)\n", 
                    c.getName(), 
                    c.getGrade().getLabel(), 
                    c.getCredit(), 
                    c.isMajor() ? ", 전공" : ""
                ));
            }
        }
    }
    
    // 보유 스펙
    List<UserSpec> specs = userSpecRepository
        .findAllByUserOrderByDateDesc(user);
    
    if (!specs.isEmpty()) {
        sb.append("- [보유 스펙]\n");
        for (UserSpec spec : specs) {
            String dateStr = (spec.getDate() != null) 
                ? String.format(" (%s)", spec.getDate()) 
                : "";
            sb.append(String.format("  - %s%s\n", 
                spec.getName(), dateStr));
        }
    }
    
    return sb.toString();
}
```

### 사용 사례

```
예시 1: "장학금 신청하면 돼?"
→ 사용자 GPA가 3.8이면
  "당신은 평점이 3.8으로 대부분의 장학금 자격이 있습니다."
→ 사용자 GPA가 2.5이면
  "당신은 평점이 2.5로 일부 장학금은 제한될 수 있습니다."

예시 2: "졸업까지 몇 학점 더?"
→ 자동 계산: 130 - 42 = 88학점 남음
  "당신은 졸업까지 88학점을 더 이수해야 합니다."

예시 3: "이 강의 실무 경험도 도움 될까?"
→ 보유 스펙 확인
  "이미 TOEIC과 정보처리기사가 있으시니, 
   실무 경험으로 더욱 강화할 수 있겠습니다."
```

---

## 💬 대화 맥락 (Conversation History)

### 목적
멀티턴 대화에서 **이전 내용을 기억**하여 자연스러운 대화 지속

### 예시

```
T1. 학생: "데이터베이스 과목 추천해줄래?"
    AI: "데이터베이스는 ... GPA는 3.8이면 강의 무난할 거 같고..."
    
T2. 학생: "아, 이 과목 어다야?"
    AI: "데이터베이스는 ... (이전 맥락 없으면 '어떤 과목?'이라고 묻는다)"
```

### 구조

```
[이전 대화 기록]
학생: "데이터베이스 과목 추천해줄래?"
AI: "데이터베이스는 core_systems으로 분리되기 전에는..."

학생: "이 과목 어다야?"
AI: "(답변)"
```

### 대화 이력 추출

```java
// streamChat() 메서드
String recentHistory = getHierarchicalContext(userMessage);

// 핵심 메서드
private String getHierarchicalContext(AiChatMessage latestMessage) {
    List<AiChatMessage> messageChain = new ArrayList<>();
    AiChatMessage current = latestMessage;
    
    // 최대 5턴까지 역추적
    for (int i = 0; i < 5 && current != null; i++) {
        messageChain.add(0, current);
        current = current.getParentMessage();
    }
    
    // 메시지들을 문자열로 조립
    StringBuilder sb = new StringBuilder();
    for (AiChatMessage msg : messageChain) {
        String role = "USER".equals(msg.getRole()) 
            ? "학생" 
            : "AI캠핑이";
        sb.append(String.format("%s: %s\n\n", 
            role, msg.getContent()));
    }
    
    return sb.toString();
}
```

### 최적화

```java
// 대화 이력 크기 제한 (프롬프트 토큰 절감)
if (recentHistory.length() > 2000) {
    recentHistory = recentHistory.substring(0, 2000) + "...";
}

// 3턴 이상 필요하지 않으면 1-2턴만 포함
int maxTurns = question.length() > 200 ? 2 : 5;
```

---

## 📄 문서 맥락 (Document Context)

### 경우 1: 현재 보고 있는 문서

```
사용자가 "공지사항 상세 화면"에서 질문할 때

API:
  GET /ai/stream-chat
  {
    "roomId": 123,
    "question": "이게 뭔가요?",
    "refNoticeId": 42,  ← 현재 보고 있는 공지 ID
    "refPostId": null,  ← null (공지만 보고 있음)
    "refPetitionId": null
  }

▼ 맥락 생성 ▼

String currentDocumentTextForRouter = buildRouterContext(specificContext);
// 공지 42의 전문을 Router에 제공

String basePrompt = buildFinalPrompt(...
    hasSpecificContext=true,    ← 문서가 있음
    ...
);
// 프롬프트에 "[사용자가 보고 있는 문서]" 섹션 포함
```

### 경우 2: 특정 문서 없음

```
사용자가 "채팅 목록"에서 새로운 대화 시작

API:
  GET /ai/stream-chat
  {
    "roomId": null,         ← 새 채팅방 생성
    "question": "장학금 언제까지?",
    "refNoticeId": null,    ← 특정 문서 없음
    "refPostId": null,
    "refPetitionId": null
  }

▼ 맥락 생성 ▼

hasSpecificContext = false
→ 프롬프트에 일반 검색 결과만 포함
```

### 코드: 문서 맥락 추출

```java
private RetrievedContext resolveSpecificContext(
    AiChatRoom chatRoom, 
    Long refNoticeId, 
    Long refPostId, 
    Long refPetitionId) {
    
    // 만약 채팅방에 저장된 source가 있으면 우선 사용
    if (chatRoom != null && chatRoom.getSourceId() != null) {
        return fetchSpecificContext(
            chatRoom.getSourceType(),
            chatRoom.getSourceId()
        );
    }
    
    // 요청에 포함된 refXxxId 사용
    return fetchSpecificContext(refNoticeId, refPostId, refPetitionId);
}

private RetrievedContext fetchSpecificContext(
    Long noticeId, Long postId, Long petitionId) {
    
    List<AiSourceDto> sources = new ArrayList<>();
    StringBuilder contextBuilder = new StringBuilder();
    
    if (noticeId != null) {
        Notice notice = noticeRepository.findById(noticeId)
            .orElseThrow(...);
        AiSourceDto sourceDto = AiSourceDto.from(notice, true);
        sources.add(sourceDto);
        contextBuilder.append("[사용자가 보고 있는 공지사항]\n")
            .append(String.format("[%s] %s\n", 
                sourceDto.sourceType(), sourceDto.title()))
            .append(String.format("- 내용: %s\n", sourceDto.content()))
            .append(String.format("- 정보: %s\n", sourceDto.metaInfo()))
            .append(String.format("- 링크: %s", sourceDto.originalUrl()));
    }
    
    if (postId != null) {
        Post post = postRepository.findById(postId)
            .orElseThrow(...);
        AiSourceDto sourceDto = AiSourceDto.from(post, true);
        sources.add(sourceDto);
        // ... 유사하게 처리
    }
    
    if (petitionId != null) {
        Petition petition = petitionRepository.findById(petitionId)
            .orElseThrow(...);
        AiSourceDto sourceDto = AiSourceDto.from(petition, true);
        sources.add(sourceDto);
        // ... 유사하게 처리
    }
    
    return new RetrievedContext(contextBuilder.toString(), sources);
}
```

---

## 🔢 ID 정규화 (ID Normalization)

### 문제 상황

```
검색 결과로 온 청크들의 targetId:
  - 공지 #42 청크 1: targetId = 42 (또는 뭔가 큼)
  - 공지 #42 청크 2: targetId = 42
  - 게시글 #103 청크: targetId = 103
  - 청원 #5 청크: targetId = 5

프롬프트에는:
  "[검색된 자료]
   [NOTICE] 공지1 (targetId=42)
   [NOTICE] 공지2 (targetId=42)
   [POST] 게시글 (targetId=103)
   [PETITION] 청원 (targetId=5)"

Citation 사용 시문제:
  "... <cite>42</cite>"
  "... <cite>103</cite>"
  
  → 동일한 번호가 중복되거나 큼
  → 사용자가 혼동할 가능성 높음
```

### 해결책: 정규화

```java
// Phase 1: 검색 결과의 ID를 1, 2, 3...으로 정규화
List<AiSourceDto> normalizedSources = new ArrayList<>();
long temporaryId = 1L;

for (AiSourceDto source : rawFinalContext.sources()) {
    normalizedSources.add(AiSourceDto.builder()
        .sourceType(source.sourceType())
        .targetId(temporaryId++)    // ← 1부터 순차
        .title(source.title())
        .content(source.content())
        .originalUrl(source.originalUrl())
        .metaInfo(source.metaInfo())
        .build());
}

RetrievedContext normalizedContext = 
    new RetrievedContext(
        rawFinalContext.contextString(), 
        normalizedSources
    );
```

### 정규화 후

```
[검색된 자료]
<cite>1</cite> [NOTICE] 공지1
<cite>2</cite> [NOTICE] 공지2
<cite>3</cite> [POST] 게시글
<cite>4</cite> [PETITION] 청원

Citation:
  "장학금은 5월 30일까지입니다. <cite>1</cite>"
  "UI 과목 평점은 4.5입니다. <cite>3</cite>"
  
→ 명확하고 간단함!
```

---

## 🔀 컨텍스트 병합 (Context Combination)

### 경우 1: 현재 문서 + 검색 결과 둘 다

```
사용자가 공지사항을 보면서 질문
→ 추가로 검색도 수행한 경우

finalContext = combineContexts(specificContext, ragResult);

결과:
  [사용자가 보고 있는 공지사항]  (현재 문서)
  
  [추가 검색 결과]                (검색 결과)
```

### 경우 2: 현재 문서만

```java
if (routing.needsSearch() == false) {
    ragResult = new RetrievedContext("", new ArrayList<>());
}

finalContext = combineContexts(specificContext, ragResult);

결과:
  [사용자가 보고 있는 공지사항]  (현재 문서만)
  [추가 검색 결과 없음]
```

### 코드

```java
private RetrievedContext combineContexts(
    RetrievedContext specific, 
    RetrievedContext rag) {
    
    StringBuilder combined = new StringBuilder();
    List<AiSourceDto> allSources = new ArrayList<>();
    
    // 특정 문서 먼저
    if (specific != null && !specific.contextString().isEmpty()) {
        combined.append(specific.contextString()).append("\n\n");
        allSources.addAll(specific.sources());
    }
    
    // RAG 결과 나중
    if (rag != null && !rag.contextString().isEmpty()) {
        combined.append("[추가 검색 결과]\n")
                .append(rag.contextString()).append("\n\n");
        allSources.addAll(rag.sources());
    }
    
    return new RetrievedContext(
        combined.toString().trim(), 
        allSources
    );
}
```

---

## 👎 맥락 제외 (Context Exclusion)

### 민감 정보 보호

```
프롬프트에는 포함되지만,
로그나 네트워크에는 저장되지 않는 정보:

✓ 학생의 GPA, 강의 이력
✓ 보유 스펙
✓ 개인화된 학업 정보

로깅 시 처리:
```java
// AiGenerationLog에는 민감 정보 제외
saveGenerationLog(aiMessage, "CHAT", mainModelName, 
    CURRENT_PROMPT_VERSION,
    // ↓ userContext는 저장하지 않음
    BigDecimal.valueOf(0.7), 
    routing.strategy().name(), 
    jsonSources,  // 검색 결과만 저장 (메타만)
    (int) chatLatencyMs, null, 0, 0, 0);
```

---

## 📊 맥락 크기 추정

### 평균 토큰 사용량

```
[사용자 정보]
  - 기본정보: 30 tokens
  - GPA/학점: 50 tokens
  - 수강이력 (3학기): 200 tokens
  - 스펙: 30 tokens
  → 소계: 310 tokens

[대화 이력]
  - 2턴 (사용자 + AI): 300 tokens
  → 소계: 300 tokens

[문서 맥락]
  - 현재 공지 전문: 500 tokens
  → 소계: 500 tokens

[검색 결과]
  - 6개 청크 + 메타: 800 tokens
  → 소계: 800 tokens

─────────────────────────────
총 맥락: ~1,910 tokens

(최종 프롬프트 ~3,000 tokens의 64%)
```

---

## 🎓 다음 학습

더 깊이 있는 이해:

1. **평가 및 로깅** → [06_Evaluation-And-Logging.md](06_Evaluation-And-Logging.md)
2. **프롬프팅 전략** → [03_Prompting-Strategy.md](03_Prompting-Strategy.md)

---

**Version**: 2.2  
**Last Updated**: 2026-04-21
