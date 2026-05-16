# 1. 빌드 단계 (JDK 21 포함된 이미지 사용)
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
COPY . .
# Gradle 실행 권한 부여 및 빌드 (테스트 제외하여 속도 향상)
RUN chmod +x ./gradlew
RUN ./gradlew bootJar -x test

# 2. 실행 단계 (가벼운 이미지 사용)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# PDF 및 엑셀 생성을 위한 폰트 라이브러리 설치
RUN apk add --no-cache fontconfig ttf-dejavu

# 빌드 단계에서 생성된 jar 파일 복사
COPY --from=builder /app/build/libs/*.jar app.jar

# 실행 명령어
ENTRYPOINT ["java", "-jar", "app.jar"]