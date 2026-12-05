# CampusYA AI 응답 로직 기술 스펙

**Version**: 2.2 (2026-04-21)  
**Status**: Production  
**Audience**: 엔지니어, PM, 데이터 과학자

> 2026-04 시점 설계 문서다. 이후 코드는 gemini-2.5-flash / gemini-2.5-flash-lite로 바뀌었고, 후보 재정렬은 LLM 대신 Vertex AI Ranking API로 한다. 모델 이름과 재정렬 부분은 코드(`AiServiceImpl`, `VertexRankingClient`, `application.yml`)를 기준으로 본다.

---

## 문서 구조

이 디렉토리는 CampusYA의 AI 응답 시스템 전체 아키텍처를 상세하게 문서화합니다.

### 각 문서의 목적과 읽는 순서

| # | 문서 | 대상 | 주요 내용 |
|---|------|------|---------|
| **00** | [Overview](00_Overview.md) | 모두 | 시스템 전체 개요, 핵심 개념, 데이터 흐름 |
| **01** | [Pipeline Architecture](01_Pipeline-Architecture.md) | 엔지니어, PM | 5단계 파이프라인, 각 단계 역할 및 상호작용 |
| **02** | [Models & Configs](02_Models-And-Configs.md) | 엔지니어, 데이터 과학자 | 사용 모델, 하이퍼파라미터, 설정값, 튜닝 포인트 |
| **03** | [Prompting Strategy](03_Prompting-Strategy.md) | 엔지니어, 콘텐츠팀 | 각 프롬프트 설계, 페르소나, 지침, 예시 |
| **04** | [Retrieval & Ranking](04_Retrieval-And-Ranking.md) | 엔지니어, 데이터 과학자 | 벡터 검색, 임베딩, 재순위 로직, 알고리즘 |
| **05** | [Context Injection](05_Context-Injection.md) | 엔지니어 | 사용자 맥락, 대화 이력, 메타데이터, 정규화 |
| **06** | [Evaluation & Logging](06_Evaluation-And-Logging.md) | 엔지니어, 분석가 | 평가 메커니즘, 로깅 스키마, 메트릭 |

---

## 빠른 이해를 위한 지도

### 처음 배우는 사람
1. [Overview](00_Overview.md) 완독 (5분)
2. [Pipeline Architecture](01_Pipeline-Architecture.md)의 **"파이프라인 흐름도"** 섹션 (10분)
3. 실제 코드: `/src/main/java/com/campusya/service/impl/AiServiceImpl.java` (streamChat 메서드)

### 성능 최적화를 담당하는 사람
1. [Models & Configs](02_Models-And-Configs.md) 읽기
2. [Retrieval & Ranking](04_Retrieval-And-Ranking.md)의 **"튜닝 가능한 파라미터"** 섹션
3. [Evaluation & Logging](06_Evaluation-And-Logging.md)의 **"메트릭 해석"** 섹션

### 프롬프트 개선을 담당하는 사람
1. [Prompting Strategy](03_Prompting-Strategy.md) 완독
2. [Context Injection](05_Context-Injection.md) 읽기
3. 실제 코드: `buildFinalPrompt()` 메서드 (AiServiceImpl.java)

---

## 주요 특징 요약

| 구성요소 | 상세 |
|---------|------|
| **메인 모델** | `gemini-2.0-flash` 또는 설정값 (application.yml) |
| **임베딩 모델** | `gemini-embedding-001` (768차원) |
| **라우팅 모델** | `gemini-2.0-flash-lite` (temperature=0.0) |
| **재순위 모델** | `gemini-2.0-flash-lite` (temperature=0.0) |
| **아키텍처** | Agentic RAG (검색 쿼리 생성 + 벡터 검색 + LLM 재순위) |
| **컨텍스트 소스** | 사용자 맥락(학업정보) + 대화이력 + 검색결과 |
| **응답 방식** | SSE 스트리밍 (실시간) |
| **출처 추적** | Citation 태그 `<cite>번호</cite>` |

---

## 시스템 메트릭

### 응답 파이프라인 레이턴시 (평균)
```
라우팅 단계:        150-300ms
검색 단계:          200-500ms  
재순위 단계:        300-600ms
생성 단계(스트리밍): 2-5초
─────────────────────
총 합계:            2.7-6.4초
```

### Token 사용량 (평균 한 번의 응답)
- Router prompt: 1.2K tokens
- Main chat: 2.5K-4K tokens
- Re-ranking: 1K-2K tokens
- **합계**: 4.7K-7K tokens

---

## 개발/운영 작업

### 모델 업그레이드
→ [Models & Configs](02_Models-And-Configs.md)의 **"모델 변경"** 섹션

### 프롬프트 개선
→ [Prompting Strategy](03_Prompting-Strategy.md)의 **"프롬프트 버전 관리"** 섹션

### 성능 튜닝
→ [Models & Configs](02_Models-And-Configs.md)의 **"하이퍼파라미터 튜닝 가이드"** 섹션

### 검색 품질 개선
→ [Retrieval & Ranking](04_Retrieval-And-Ranking.md)의 **"검색 품질 평가"** 섹션

### 로그 분석 및 모니터링
→ [Evaluation & Logging](06_Evaluation-And-Logging.md)

---

## 관련 코드

### 주요 파일들
```
src/main/java/com/campusya/
├── service/impl/
│   └── AiServiceImpl.java           # 메인 구현 (streamChat, smartRetrieve 등)
├── util/
│   └── LlmRouter.java              # 라우팅 로직
├── repository/ai/
│   ├── AiChatMessageRepository.java
│   ├── DocumentChunkRepository.java # 벡터 DB 쿼리
│   └── AiGenerationLogRepository.java
└── dto/ai/
    ├── AiStreamRequestDto.java
    └── AiRoutingResponse.java
```

### 설정 파일
```
src/main/resources/
├── application.yml                 # 모델명, 디버그 플래그
└── templates/
    └── auth-email.html
```

---

## 의존성 및 외부 서비스

| 서비스 | 역할 | 설정 |
|--------|------|------|
| Google Gemini API | LLM, 임베딩, 라우팅 | API Key (application.yml) |
| Vector DB | 문서 청크 저장 및 검색 | PostgreSQL + pgvector |
| Spring Data JPA | ORM | - |
| Jackson | JSON 직렬화/역직렬화 | - |

---

## 중요 노트

### 환각(Hallucination) 방지
- Router가 생성한 검색 쿼리를 **정확히 따름**
- Citation 규칙: 제공된 청크에 없는 번호는 **절대 사용 금지**
- [Prompting Strategy](03_Prompting-Strategy.md)의 **"Citation 규칙"** 참고

### 성능
- Token 사용량이 높으면 비용 증가
- 재순위 단계가 병목이 될 수 있음
- [Models & Configs](02_Models-And-Configs.md)의 **"최적화 전략"** 참고

### 사용자 데이터 보호
- 학업 정보(GPA, 강의 이력)는 민감 정보
- 로그에 직접 기록하지 않음
- [Evaluation & Logging](06_Evaluation-And-Logging.md)의 **"데이터 보호"** 참고

---

## 버전 히스토리

| 버전 | 일자 | 변경사항 |
|------|------|---------|
| v2.2 | 2026-04-21 | Agentic Router + Re-ranking 도입, SSE 스트리밍 |
| v2.1 | 2026-03-15 | 평가(Evaluation) 메커니즘 추가 |
| v2.0 | 2026-02-01 | RAG 파이프라인 도입, V1 Deprecate |
| v1.0 | 2025-10-01 | 초기 배포 |

---

## 문의 및 개선 사항

이 문서에 대한 의견, 오류 수정, 개선 제안은:
- Slack: #ai-engineering
- GitHub Issues: `docs/ai-response-spec` 태그
- 코드 리뷰 시 피드백

---

**마지막 수정**: 2026-04-21  
**담당자**: AI Engineering Team
