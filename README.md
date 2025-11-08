#  CampusYa API Server (Backend)

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.java.net/)
[![Spring](https://img.shields.io/badge/Spring_Boot-3.5.6-6DB33F?style=for-the-badge&logo=spring&logoColor=white)](https://spring.io/projects/spring-boot)
[![Gradle](https://img.shields.io/badge/Gradle-Kotlin_DSL-02303A?style=for-the-badge&logo=gradle&logoColor=white)](https://gradle.org)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org)
[![Redis](https://img.shields.io/badge/Redis-DC382D?style=for-the-badge&logo=redis&logoColor=white)](https://redis.io)
[![AWS S3](https://img.shields.io/badge/AWS_S3-569A31?style=for-the-badge&logo=amazon-s3&logoColor=white)](https://aws.amazon.com/s3/)

CampusYa: 대학생을 위한 AI 기반 생활 도우미 & 커뮤니티 플랫폼의 REST API 서버입니다.

---

## 🖥️ 1. 개발 환경

이 프로젝트는 **GitHub Codespaces**를 기본 개발 환경으로 사용하도록 설정되어 있습니다.
* Codespace 환경에는 Java 21, Gradle, PostgreSQL, Redis 등 필요한 도구가 사전 설치되어 있습니다.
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
* **AI:** Google Gemini (`gemini-1.5-flash`)

---

## 🔑 3. 환경 변수 설정 (필수)

이 프로젝트는 실행 시 **`.env`** 파일 또는 **GitHub Codespaces Secrets**를 통해 민감한 키 값을 주입받습니다. `application.yml` 파일이 이 변수들을 `${...}` 구문을 통해 참조합니다.

### GitHub Codespaces (권장)
1.  레포지토리의 `Settings` > `Secrets and variables` > `Codespaces`로 이동합니다.
2.  아래 **[환경 변수 목록]**에 있는 **모든 키**(예: `DB_URL`, `GEMINI_API_KEY` 등)를 Repository secrets에 등록합니다.
3.  Codespace를 재시작하면 자동으로 환경 변수가 적용됩니다.

### 로컬 환경 (또는 .env)
1.  프로젝트의 루트 디렉터리(이 `README.md` 파일이 있는 위치)에 **`.env`** 파일을 생성합니다.
2.  아래 **[환경 변수 목록]**을 복사하여 `.env` 파일에 붙여넣고, `[Your-Key-Here]` 부분을 실제 값으로 모두 채웁니다.
3.  (`build.gradle.kts`에 포함된 `dotenv-kotlin` 라이브러리가 실행 시 `.env` 파일을 자동으로 읽어들입니다.)

---

#### [환경 변수 목록 (`.env` 파일 예시)]
```env
# 1. JWT (필수)
# - JWT 토큰 서명에 사용할 64바이트 이상의 강력한 비밀 키
JWT_SECRET_KEY=[Your-JWT-Secret-Key-Here]

# 2. 데이터베이스 (Supabase PostgreSQL)
# - Supabase 프로젝트 > Settings > Database > Connection string (URI)에서 복사
# - [YOUR-PASSWORD] 부분을 실제 DB 비밀번호로 변경
DB_URL=jdbc:postgresql://[your-supabase-host]:5432/postgres
DB_USER=postgres
DB_PASSWORD=[your-supabase-db-password]

# 3. 캐시 (Upstash Redis)
# - Upstash Console > [Database] > Details
REDIS_HOST=[your-upstash-host]
REDIS_PORT=[your-upstash-port]
REDIS_PASSWORD=[your-upstash-password]

# 4. 메일 (GMAIL SMTP 기준)
# - Google 계정 > 보안 > 2단계 인증 > 앱 비밀번호 (16자리)
GMAIL_USER=[your-gmail-id]@gmail.com
GMAIL_PASSWORD=[your-gmail-app-password]

# 5. 파일 스토리지 (AWS S3)
CLOUD_AWS_S3_BUCKET=[your-s3-bucket-name]
CLOUD_AWS_REGION_STATIC=ap-northeast-2
CLOUD_AWS_CREDENTIALS_ACCESS-KEY=[your-aws-access-key]
CLOUD_AWS_CREDENTIALS_SECRET-KEY=[your-aws-secret-key]

# 6. AI (Google Gemini)
GEMINI_API_KEY=[Your-Google-Gemini-API-Key-Here]
'''

🏃‍♂️ 4. 서버 실행
환경 변수 설정이 완료된 후, 터미널에서 다음 명령어를 실행합니다.

Bash

./gradlew bootrun
⚠️ DB 스키마 (ddl-auto) 참고

application.yml의 ddl-auto가 validate로 설정되어 있습니다. 이는 실행 시 데이터베이스 스키마가 Entity 코드와 일치해야 함을 의미합니다.

DB가 비어있다면, 최초 1회 ddl-auto: create로 변경하여 실행해 테이블을 생성한 뒤, 다시 validate로 원복하는 것을 권장합니다.

🔗 5. API 명세 (Swagger)
서버가 정상적으로 실행되면, 아래 URL을 통해 API 문서를 확인하고 테스트할 수 있습니다.

Swagger UI: http://localhost:8080/swagger-ui/index.html

(Codespace): https://[Codespace-URL]-8080.app.github.dev/swagger-ui/index.html (포트 포워딩된 주소로 자동 접속)

🌍 6. 관련 링크
Frontend Repository: [CampusYA-FE 레포지토리 URL]

Service Design Doc: [Notion 기획서 링크]
