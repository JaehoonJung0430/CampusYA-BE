# CampusYA-BE

CampusYA 백엔드 API 서버. CampusYA는 대학생용 공지·커뮤니티·청원 서비스이고, 학교 공지와 게시글을 근거로 답하는 AI 채팅이 붙어 있다.

- 서비스: https://campusya.kr
- 크롤러: [CampusYA-Crawler](https://github.com/CampusYA/CampusYA-Crawler)

## 기능

- **AI 채팅 (RAG)**: 질문을 라우터 모델이 먼저 분류하고, 필요하면 공지·게시글·청원 청크를 pgvector 벡터 검색과 pg_trgm 키워드 검색으로 찾는다. 후보는 Vertex AI Ranking API로 다시 정렬한 뒤 Gemini로 답을 만들고 SSE로 스트리밍한다. 답에는 `<cite>` 태그로 출처 번호를 붙인다.
- **화면 맥락**: 사용자가 보고 있던 공지나 게시글을 채팅방에 연결해 두고, 그 문서를 기준으로 답한다.
- **임베딩 시점**: 공지와 청원은 저장할 때 청크로 나눠 임베딩한다. 게시글은 좋아요 10개 또는 스크랩 5개를 넘으면 비동기로 임베딩한다.
- **청원**: 서명, 상태 관리(진행·대기·만료·답변), 학생회 답변. 결과 보고서는 PDF와 Excel로 만들어 암호화된 ZIP으로 보낸다.
- **커뮤니티**: 게시판, 게시글, 댓글, 좋아요·스크랩, 신고. AI 답변 신고는 사유를 계층형으로 받는다.
- **인증**: 학교 이메일 인증 가입, JWT, 카카오·구글·애플 소셜 로그인.
- **V2 API**: 로그인하지 않은 사용자에게 공지·게시판·청원 목록을 공개하는 엔드포인트.

## 기술 스택

| 구분 | 사용 |
|---|---|
| 언어, 프레임워크 | Java 21, Spring Boot 3.5.6, Gradle (Kotlin DSL) |
| DB | PostgreSQL (Supabase), pgvector, pg_trgm, QueryDSL |
| 캐시, 토큰 | Redis (Upstash) |
| 파일 | Cloudflare R2 (S3 호환) |
| AI | Vertex AI: gemini-2.5-flash, gemini-2.5-flash-lite, gemini-embedding-001 (768차원), Ranking API |
| 메일 | Resend |
| 문서 | Springdoc (Swagger UI) |

## 실행

### 1. 환경 변수

`application.yml`이 읽는 값이다. 루트의 `.env`나 실행 환경에 넣는다.

```env
DB_URL=jdbc:postgresql://<host>:6543/postgres
DB_USER=
DB_PASSWORD=

REDIS_HOST=
REDIS_PORT=6379
REDIS_PASSWORD=

CLOUD_AWS_S3_BUCKET=
CLOUD_AWS_S3_PRIVATE_BUCKET=
CLOUD_AWS_S3_ENDPOINT=
CLOUD_AWS_REGION_STATIC=
CLOUD_AWS_CREDENTIALS_ACCESS-KEY=
CLOUD_AWS_CREDENTIALS_SECRET-KEY=
R2_PUBLIC_DOMAIN=

JWT_SECRET_KEY=
ENCRYPT_SECRET_KEY=
RESEND_API_KEY=
APP_URL=

# 배포 환경에서는 서비스 계정 JSON 내용을 그대로 넣는다.
# 비어 있으면 루트의 service-account-key.json을 읽는다.
GOOGLE_CREDENTIALS_JSON=
```

### 2. Google Cloud 인증

로컬에서는 Vertex AI 권한이 있는 서비스 계정 키를 받아 프로젝트 루트에 `service-account-key.json`으로 둔다. 이 파일은 커밋하지 않는다.

### 3. DB 확장

```sql
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
```

`vector` 확장이 없으면 시작할 때 `column type "vector" not found` 오류가 난다.

### 4. 서버

```bash
./gradlew bootRun
```

API 문서는 `http://localhost:8080/swagger-ui/index.html`에서 볼 수 있다.

## 구조

```
src/main/java/com/campusya
├── config       보안, 비동기, Swagger, R2, Vertex AI 설정
├── controller   REST API (V2*는 비로그인 공개용)
├── domain       엔티티
├── dto
├── repository   JPA, QueryDSL, 벡터 검색 네이티브 쿼리
├── service      비즈니스 로직, RAG 파이프라인, 청원 보고서
└── util         LLM 라우터, Ranking API 클라이언트, JWT
```

AI 응답 파이프라인 설명은 [docs/ai-response-spec](docs/ai-response-spec/README.md)에 있다.
