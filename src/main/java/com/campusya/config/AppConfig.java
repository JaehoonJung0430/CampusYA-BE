package com.campusya.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

@Configuration
public class AppConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Bean
    public Client genAiClient(
            @Value("${ai.google.project-id}") String projectId,
            @Value("${ai.google.location}") String location,
            // 기존: 로컬용 파일 경로
            @Value("${ai.google.credentials-path}") String credentialsPath,
            // 추가: 배포용 환경 변수 (없으면 null로 처리해서 로컬 에러 방지)
            @Value("${GOOGLE_CREDENTIALS_JSON:#{null}}") String googleCredentialsJson
    ) throws IOException {

        InputStream credentialsStream;

        // [로직] 환경 변수(JSON 내용)가 있으면 그걸 쓰고, 없으면 파일(Local)을 읽는다.
        if (googleCredentialsJson != null && !googleCredentialsJson.isBlank()) {
            // 1. Production (Railway): 환경 변수 문자열을 스트림으로 변환
            System.out.println("✅ [AppConfig] Using GOOGLE_CREDENTIALS_JSON from Environment Variable.");
            credentialsStream = new ByteArrayInputStream(googleCredentialsJson.getBytes(StandardCharsets.UTF_8));
        } else {
            // 2. Local (Dev): 파일 경로에서 읽기
            System.out.println("✅ [AppConfig] Using local file: " + credentialsPath);
            credentialsStream = new FileInputStream(credentialsPath);
        }

        // 구글 인증 객체 생성 (스코프 설정 포함)
        GoogleCredentials credentials = GoogleCredentials.fromStream(credentialsStream)
                .createScoped(Collections.singletonList("https://www.googleapis.com/auth/cloud-platform"));

        return Client.builder()
                .vertexAI(true)
                .project(projectId)
                .location(location)
                .credentials(credentials)
                .build();
    }
}