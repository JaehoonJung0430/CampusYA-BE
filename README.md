# 📘 CampusYA API Server (Backend)

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.java.net/)
[![Spring](https://img.shields.io/badge/Spring_Boot-3.5.6-6DB33F?style=for-the-badge&logo=spring&logoColor=white)](https://spring.io/projects/spring-boot)
[![Gradle](https://img.shields.io/badge/Gradle-Kotlin_DSL-02303A?style=for-the-badge&logo=gradle&logoColor=white)](https://gradle.org)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org)
[![Redis](https://img.shields.io/badge/Redis-DC382D?style=for-the-badge&logo=redis&logoColor=white)](https://redis.io)
[![Google Gemini](https://img.shields.io/badge/AI-Gemini_2.0_Flash-4285F4?style=for-the-badge&logo=google&logoColor=white)](https://deepmind.google/technologies/gemini/)

**CampusYA**: 대학생을 위한 AI 기반 생활 도우미 & 커뮤니티 플랫폼의 **백엔드 API 서버**입니다.
최신 **RAG (Retrieval-Augmented Generation)** 기술을 적용하여, 학교 공지사항과 커뮤니티 정보를 기반으로 환각(Hallucination) 없는 정확한 답변을 제공합니다.

---

## 🌟 핵심 기능 (Key Features)

### 🤖 AI RAG System (Hybrid Search)
* **Context-Aware Chat:** 사용자가 현재 보고 있는 공지사항이나 게시글을 인식하여, 해당 문맥 안에서 정확하게 답변합니다.
* **Context Persistence:** 다른 화면으로 이동했다가 돌아와도 대화 맥락과 채팅방이 그대로 유지됩니다.
* **Hybrid Search:** 키워드 검색(FTS)과 벡터 유사도 검색(Vector Similarity)을 결합하여 최적의 정보를 찾아냅니다.

### 📄 Smart Documents
* **Notice / Petition:** 작성 즉시 AI 임베딩(Vector)이 생성되어 실시간 검색에 반영됩니다.
* **Post:** 좋아요/스크랩 수가 일정 기준(Like 10 or Scrap 5)을 넘으면 자동으로 임베딩되어 인기 정보를 학습합니다.

### ⚡ Performance & Optimization
* **Async Processing:** AI 요약, 제목 생성, 다중 검색 쿼리를 비동기 병렬로 처리하여 빠른 응답 속도를 보장합니다.
* **Traffic Optimization:** AI 추론 후 클라이언트 전송 시에는 본문을 제외(`content: null`)하여 데이터 사용량을 최소화합니다.

---

## 🛠️ 기술 스택 (Tech Stack)

| Category | Technology | Description |
| :--- | :--- | :--- |
| **Language** | Java 21 | Latest LTS Version |
| **Framework** | Spring Boot 3.5.6 | Core Backend Framework |
| **Build Tool** | Gradle (Kotlin DSL) | Dependency Management |
| **Database** | PostgreSQL (Supabase) | RDB & Vector Store (`pgvector`) |
| **Cache / Auth** | Redis (Upstash) | Token Storage & Caching |
| **File Storage** | Cloudflare R2 | Image Uploads |
| **AI Engine** | Google Gemini | Chat (2.0 Flash) & Embedding (Multilingual-002) |
| **API Docs** | Springdoc | Swagger UI |

---

## 🚀 시작하기 (Getting Started)

### 1. 환경 변수 및 인증 설정

#### A. `.env` 파일 설정
프로젝트 루트 디렉토리에 `.env` 파일을 생성하고 아래 내용을 채워주세요.

```env
# 1. Database (PostgreSQL)
DB_URL=jdbc:postgresql://[your-host]:6543/postgres
DB_USER=postgres.[postgres user]
DB_PASSWORD=[your-db-password]

# 2. Redis
REDIS_HOST=[your-redis-host]
REDIS_PORT=6379
REDIS_PASSWORD=[your-redis-password]

# 3. Mail (Gmail SMTP)
GMAIL_USER=[your-gmail]@gmail.com
GMAIL_PASSWORD=[your-app-password]

# 4. Storage (Cloudflare R2 - AWS S3 호환)
AWS_S3_BUCKET_NAME=[your-bucket-name]
AWS_S3_REGION=ap-northeast-2
AWS_ACCESS_KEY_ID=[your-access-key]
AWS_SECRET_ACCESS_KEY=[your-secret-key]

# R2 Public Domain (이미지 조회용)
R2_PUBLIC_DOMAIN=[R2-publi-domain]

# 5. Security (JWT)
JWT_SECRET_KEY=[your-secret-key]

# 6. AI (Google Vertex AI)
# - Google Cloud Platform 프로젝트 ID
GCP_PROJECT_ID=campusya-2025
# (중요: service-account-key.json 파일이 프로젝트 루트에 있어야 함)
````

#### B. Google Cloud 인증 (필수!)
Gemini AI 사용을 위해 **Service Account Key** 파일이 필요합니다.
1. Google Cloud Console에서 서비스 계정 키(JSON)를 다운로드합니다.
2. 파일 이름을 **service-account-key.json**으로 변경합니다.
3. 프로젝트의 루트 디렉토리 (이 README.md가 있는 곳)에 파일을 위치시킵니다.
> ⚠️ *`service-account-key.json`은 보안상 git에 업로드되지 않도록 `.gitignore`에 등록되어 있어야 합니다.*


### 2\. 데이터베이스 초기 설정 (필수\!)

PostgreSQL에서 벡터 기능을 사용하기 위해 **반드시 아래 SQL 명령어를 직접 실행**하여 확장 모듈을 활성화해야 합니다.

```sql
-- DB 콘솔(SQL Editor)에서 실행
CREATE EXTENSION vector;
```

> ⚠️ *이 작업이 누락되면 서버 실행 시 `column type "vector" not found` 에러가 발생합니다.*

### 3\. 서버 실행

```bash
./gradlew bootrun
```

-----

## 🔗 API 명세 (Swagger)

서버가 정상적으로 실행되면 아래 주소에서 API 문서를 확인하고 테스트할 수 있습니다.

  * **Local:** `http://localhost:8080/swagger-ui/index.html`
  * **Prod/Dev:** `https://[Server-URL]/swagger-ui/index.html`

-----

## 📂 프로젝트 구조

```bash
src/main/java/com/campusya
├── config          # Async, Security, Swagger, Vector Converter 설정
├── controller      # REST API 진입점
├── domain          # Entity (User, Post, Notice, AiChatRoom...)
├── dto             # Request/Response DTO
├── repository      # JPA Repository (Native Query for Vector Search)
├── service         # 비즈니스 로직 (AI RAG, Context Logic)
└── util            # LLM Router, JWT Utils
```

-----

## 🌍 관련 링크

  * **Frontend Repository:** [CampusYA-FE 레포지토리 URL]
  * **Crawler Repository:** *(별도 레포지토리로 분리됨)*
  * **Service Design Doc:** [Notion 기획서 링크]

<!-- end list -->

```
```
