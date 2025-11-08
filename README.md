# CampusYa API Server (Backend)

CampusYa: 대학생을 위한 AI 기반 생활 도우미 & 커뮤니티 플랫폼의 REST API 서버입니다.

---

## 🖥️ 1. 개발 환경
이 프로젝트는 **GitHub Codespaces**를 기본 개발 환경으로 사용하도록 설정되어 있습니다.
* Codespace 환경에는 Java 21, Gradle, PostgreSQL, Redis 등 필요한 모든 도구가 사전 설치되어 있습니다.
* 로컬 환경에서 개발할 경우, **[2. 기술 스택]**에 명시된 버전과 동일한 환경을 직접 구성해야 합니다.

---

## 🛠️ 2. 기술 스택 (Tech Stack)
* **Language:** Java 21
* **Framework:** Spring Boot 3.5.6
* **Build Tool:** Gradle (Kotlin DSL)
* **Database:** PostgreSQL (Cloud: Supabase)
* **Cache / Auth:** Redis (Cloud: Upstash)
* **File Storage:** AWS S3
* **Authentication:** Spring Security & JWT (Access/Refresh Token)
* **API Docs:** Springdoc (Swagger-UI)
* **AI:** OpenAI API

---

## 🔑 3. 환경 변수 설정 (필수)
이 프로젝트는 실행 시 **`.env`** 파일 또는 **GitHub Codespaces Secrets**를 통해 민감한 키 값을 주입받습니다.

### GitHub Codespaces (권장)
1.  레포지토리의 `Settings` > `Secrets and variables` > `Codespaces`로 이동합니다.
2.  아래 **[환경 변수 목록]**에 있는 모든 키(예: `JWT_SECRET_KEY`, `SPRING_DATASOURCE_URL` 등)를 Repository secrets에 등록합니다.
3.  Codespace를 재시작하면 자동으로 환경 변수가 적용됩니다.

### 로컬 환경 (또는 .env)
1.  프로젝트의 루트 디렉터리(이 `README.md` 파일이 있는 위치)에 `.env` 파일을 생성합니다.
2.  아래 **[환경 변수 목록]**을 복사하여 `.env` 파일에 붙여넣고, `[Your-Key-Here]` 부분을 실제 값으로 모두 채웁니다.
3.  `build.gradle.kts` 파일에 `dotenv-kotlin` 라이브러리가 포함되어 있어, 실행 시 자동으로 `.env` 파일을 읽어들입니다.

---

#### [환경 변수 목록]
```env
# 1. JWT (필수)
# - JWT 토큰 서명에 사용할 64바이트 이상의 강력한 비밀 키
JWT_SECRET_KEY=[Your-JWT-Secret-Key-Here]

# 2. 데이터베이스 (Supabase PostgreSQL)
# - Supabase 프로젝트 > Settings > Database > Connection string (URI)
SPRING_DATASOURCE_URL=jdbc:postgresql://[your-supabase-host]:5432/postgres
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=[your-supabase-db-password]

# 3. 캐시 (Upstash Redis)
# - Upstash Console > [Database] > Details > REST API
SPRING_DATA_REDIS_HOST=[your-upstash-host]
SPRING_DATA_REDIS_PORT=6379
SPRING_DATA_REDIS_PASSWORD=[your-upstash-password]

# 4. 메일 (GMAIL SMTP 기준)
# - Google 계정 > 보안 > 2단계 인증 > 앱 비밀번호 (16자리)
SPRING_MAIL_HOST=smtp.gmail.com
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=[your-gmail-id]@gmail.com
SPRING_MAIL_PASSWORD=[your-gmail-app-password]

# 5. 파일 스토리지 (AWS S3)
CLOUD_AWS_S3_BUCKET=[your-s3-bucket-name]
CLOUD_AWS_REGION_STATIC=ap-northeast-2
CLOUD_AWS_CREDENTIALS_ACCESS-KEY=[your-aws-access-key]
CLOUD_AWS_CREDENTIALS_SECRET-KEY=[your-aws-secret-key]

# 6. AI (OpenAI)
AI_OPENAI_API_KEY=sk-[Your-OpenAI-API-Key-Here]
🏃‍♂️ 4. 서버 실행
환경 변수 설정이 완료된 후, 터미널에서 다음 명령어를 실행합니다.

Bash

./gradlew bootrun
Gradle 데몬이 시작되고 의존성을 빌드한 후, Spring Boot 애플리케이션이 실행됩니다.

Codespace 환경에서는 실행과 동시에 포트(8080)가 자동으로 포워딩됩니다.

🔗 5. API 명세 (Swagger)
서버가 정상적으로 실행되면, 아래 URL을 통해 API 문서를 확인하고 테스트할 수 있습니다.

Swagger UI: http://localhost:8080/swagger-ui/index.html

(Codespace 환경에서는 포트 포워딩된 [Codespace-URL]-8080.app.github.dev/swagger-ui/index.html 주소로 접속)
