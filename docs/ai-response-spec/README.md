# AI 채팅 응답 구조

AI 채팅 한 번이 어떤 단계를 거쳐 답을 만드는지 정리한 문서다. 진입점은 `AiServiceImpl.streamChat`이고, 숫자는 모두 현재 코드 기준이다.

## 흐름

```
질문
 → 1. 라우팅        gemini-2.5-flash-lite가 검색 필요 여부, 검색 대상, 검색어, 키워드를 JSON으로 반환
 → 2. 검색          검색어마다 임베딩 → pgvector + pg_trgm 하이브리드 검색 (공지 8, 게시글 8, 청원 4)
 → 3. 재정렬        Vertex AI Ranking API로 상위 8개, 점수 0.4 미만 제외, 최대 4개 문서
 → 4. 컨텍스트 조립  앞뒤 청크를 붙이고 문서 단위로 묶어 [문서 N] 번호 부여
 → 5. 생성          gemini-2.5-flash, SSE 스트리밍
```

응답은 SSE 이벤트로 나간다.

| 이벤트 | 내용 |
|---|---|
| `progress` | 검색 단계(`SEARCHING`, `FILTERING`)와 키워드, 후보 수 |
| `sources` | 답에 쓰인 문서 목록. 프론트는 `<cite>N</cite>`를 이 순서로 ①②③에 대응시킨다 |
| `message` | 답변 텍스트 조각 |
| `metadata` | 채팅방 ID, 저장된 메시지 ID |

## 1. 라우팅

`LlmRouter`가 질문, 최근 대화, 현재 날짜와 학기, 사용자 소속과 학업 정보, 사용자가 보고 있던 문서를 넣고 다음 값을 받는다. 응답은 스키마를 지정한 JSON이고 temperature는 0이다.

| 필드 | 의미 |
|---|---|
| `needsSearch` | 검색이 필요한지. 인사나 잡담이면 false |
| `intents` | 검색 대상: `NOTICE`, `POST`, `PETITION` |
| `searchQueries` | 대화 맥락을 반영해 다시 쓴 벡터 검색어 (여러 개 가능) |
| `keywords` | 키워드 일치 검색에 쓸 단어 |
| `strategy` | `ACCURACY`, `RECENCY`, `POPULAR` |

라우터 호출이 실패하면 검색 없이 일반 대화로 처리한다. 요청에 `forceSearch`가 있으면 라우터를 건너뛰고 세 대상을 모두 검색한다.

## 2. 검색

문서는 저장할 때 청크로 나눠 `document_chunk` 테이블에 임베딩과 함께 넣는다. 임베딩 모델은 gemini-embedding-001이고 768차원이다.

| 대상 | 청크 생성 시점 | 청크 크기 |
|---|---|---|
| 공지 | 크롤러가 수집할 때 | 800자 |
| 청원 | 작성할 때 | 800자 |
| 게시글 | 좋아요 10개 또는 스크랩 5개를 넘었을 때 | 400~800자 |

검색어마다 임베딩을 만들어 병렬로 `DocumentChunkRepository.findByHybridSearch`를 호출한다. 대상별로 벡터 거리 순 100개를 뽑은 뒤 점수를 다시 매긴다. 점수는 낮을수록 좋다.

```
점수 = 벡터 거리 × 0.7 − 키워드 유사도 합 × 0.5 − 인기 보정
```

- 키워드 유사도: 키워드마다 본문과 제목의 `word_similarity` 중 큰 값
- 인기 보정: 공지 스크랩 × 0.01, 게시글 좋아요 × 0.001 + 스크랩 × 0.005, 청원 서명 × 0.004

대상별 상위 개수는 공지 8, 게시글 8, 청원 4다. 공지는 본인 캠퍼스와 같은 학교의 공통 캠퍼스 것만, 게시글과 청원은 본인 캠퍼스 것만 검색한다. 여러 검색어에서 같은 청크가 나오면 하나만 남긴다.

## 3. 재정렬

후보 청크 앞에 출처 정보(공지: 대상 학과, 카테고리, 조회수 / 게시글: 게시판, 좋아요 / 청원: 상태, 서명 수)를 붙여 Vertex AI Ranking API에 보낸다. 쿼리는 라우터가 만든 첫 번째 검색어다.

- 상위 8개를 받고 점수 0.4 미만은 버린다.
- 서로 다른 문서는 최대 4개까지만 남긴다.
- API가 실패하면 하이브리드 검색 상위 3개를 쓴다.

## 4. 컨텍스트 조립

- 고른 청크의 앞뒤 청크를 한 번의 쿼리로 가져와 붙인다.
- 같은 문서의 청크는 하나로 묶고, 제목이 같은 문서는 본문을 한 번만 넣는다.
- 사용자가 특정 공지, 게시글, 청원 화면에서 채팅을 열었다면 그 문서를 맨 앞에 둔다.
- 최종 순서대로 `[문서 1]`, `[문서 2]`... 번호를 붙인다. 이 번호가 `sources` 이벤트 순서와 같다.

## 5. 생성

시스템 프롬프트(`buildSystemInstructionText`)에는 다음이 들어간다.

- 캐릭터 이름과 말투 (기본: 캠비, 반말). 학교 선배가 후배에게 답하는 설정
- 사용자 학교, 캠퍼스, 학업 정보 (`getUserAcademicContext`)
- `[문서 N]` 컨텍스트와 인용 규칙: 제공된 번호만 `<cite>N</cite>`로 인용
- 대화 이력: 최근 메시지 4개. AI 답변은 300자에서 자른다

검색 결과가 하나도 없으면 Google Search grounding 도구를 켜고, 이때 얻은 정보에는 `<cite>`를 붙이지 않는다. 설정은 `maxOutputTokens` 4096, temperature 0.7이다.

첫 질문이면 gemini-2.5-flash-lite로 채팅방 제목을 따로 만든다.

## 로그와 평가

`ai_generation_log`에 단계별 기록을 남긴다.

| task_type | 모델 | 기록 |
|---|---|---|
| `ROUTER` | gemini-2.5-flash-lite | 지연 시간, 토큰 수 |
| `RE_RANKING_API` | vertex-ranking | 지연 시간 |
| `CHAT` | gemini-2.5-flash | 프롬프트 버전, 검색 전략, 사용한 출처, 지연 시간 |
| `PETITION_SUMMARY` | gemini-2.5-flash-lite | 청원 서명 의견 요약 |

사용자는 답변마다 좋아요/싫어요를 누르거나 취소할 수 있고(`/ai/messages/{id}/evaluations`). 출처 클릭·펼치기 같은 상호작용은 `/ai/messages/{id}/interactions`로 기록한다. 잘못된 답은 신고 사유를 3단계로 골라 신고한다.

로그 레벨을 DEBUG로 두면 라우팅 결과, 단계별 지연 시간(TTFT 포함), 재정렬 후보와 점수, 최종 프롬프트가 출력된다.

## 관련 코드

| 파일 | 역할 |
|---|---|
| `service/impl/AiServiceImpl.java` | 전체 파이프라인, 프롬프트, 컨텍스트 조립 |
| `util/LlmRouter.java` | 라우팅 |
| `util/VertexRankingClient.java` | Ranking API 호출 |
| `repository/ai/DocumentChunkRepository.java` | 청크 저장, 하이브리드 검색 쿼리 |
| `controller/AiController.java` | API와 프론트용 SSE 처리 안내 (Swagger) |
