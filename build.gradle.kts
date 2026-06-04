plugins {
	java
	id("org.springframework.boot") version "3.5.6"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.campusya"
version = "0.0.1-SNAPSHOT"
description = "CampusYA MVP – 대학 생활 도우미 AI 서비스"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

configurations {
	compileOnly {
		extendsFrom(configurations.annotationProcessor.get())
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-mail")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-web")
	compileOnly("org.projectlombok:lombok")
	developmentOnly("org.springframework.boot:spring-boot-devtools")
	runtimeOnly("org.postgresql:postgresql")
	annotationProcessor("org.projectlombok:lombok")
	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testRuntimeOnly("com.h2database:h2")
	testImplementation("org.springframework.security:spring-security-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	implementation("io.github.cdimascio:java-dotenv:5.2.2")
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.6")
	implementation("org.springframework.boot:spring-boot-starter-data-redis")
	implementation("io.hypersistence:hypersistence-utils-hibernate-63:3.9.0")
	implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
	
	// JWT 라이브러리
    implementation("io.jsonwebtoken:jjwt-api:0.11.5")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.11.5")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.11.5")

	// implementation("com.google.genai:google-genai:1.23.0")

	// [확정] Google Gen AI SDK (Vertex AI 통합)
    implementation("com.google.genai:google-genai:1.28.0")

	implementation(platform("software.amazon.awssdk:bom:2.20.47"))
    implementation("software.amazon.awssdk:s3")

	// Resend 라이브러리
    implementation("com.resend:resend-java:2.0.0")

	// QueryDSL
    implementation("com.querydsl:querydsl-jpa:5.0.0:jakarta")
    annotationProcessor("com.querydsl:querydsl-apt:5.0.0:jakarta")
    annotationProcessor("jakarta.annotation:jakarta.annotation-api")
    annotationProcessor("jakarta.persistence:jakarta.persistence-api")

	// 라이브러리 이름 변경 (-openpdf 제거) 및 안정화 버전으로 변경
    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")
    implementation("org.knowm.xchart:xchart:3.8.8")
    implementation("org.xhtmlrenderer:flying-saucer-pdf:9.12.0")
    implementation("net.lingala.zip4j:zip4j:2.11.5")

	// Redis Lettuce 커넥션 풀을 활성화하기 위한 필수 라이브러리
    implementation("org.apache.commons:commons-pool2")
}

tasks.withType<Test> {
	useJUnitPlatform()
}

tasks.withType<JavaCompile> {
    options.compilerArgs.add("-parameters")
}
