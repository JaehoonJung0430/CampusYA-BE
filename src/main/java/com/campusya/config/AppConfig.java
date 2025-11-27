package com.campusya.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Collections; // 추가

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
            @Value("${ai.google.credentials-path}") String credentialsPath
    ) throws IOException {
        
        // [수정] Google Cloud Platform 범용 스코프 추가
        // "https://www.googleapis.com/auth/cloud-platform" 스코프를 추가해야
        // Vertex AI API를 호출할 수 있는 Access Token이 정상적으로 발급됩니다.
        GoogleCredentials credentials = GoogleCredentials.fromStream(new FileInputStream(credentialsPath))
                .createScoped(Collections.singletonList("https://www.googleapis.com/auth/cloud-platform"));

        return Client.builder()
                .vertexAI(true)
                .project(projectId)
                .location(location)
                .credentials(credentials)
                .build();
    }
}