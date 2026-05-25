package com.campusya.util;

import com.campusya.dto.ai.RankingApiDto;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

@Slf4j
@Component
public class VertexRankingClient {

    private final RestTemplate restTemplate;
    private final String endpointUrl;
    private final GoogleCredentials credentials;

    public VertexRankingClient(
            RestTemplate restTemplate,
            @Value("${ai.google.project-id}") String projectId,
            @Value("${ai.google.location:global}") String location,
            @Value("${ai.google.credentials-path}") String credentialsPath,
            @Value("${GOOGLE_CREDENTIALS_JSON:#{null}}") String googleCredentialsJson
    ) throws IOException {
        this.restTemplate = restTemplate;

        // 마크다운 링크 문법 제거하고 순수 URL 문자열만 사용
        this.endpointUrl = String.format(
                "https://discoveryengine.googleapis.com/v1alpha/projects/%s/locations/%s/rankingConfigs/default_config:rank",
                projectId, 
                location
        );

        // AppConfig와 동일한 로직으로 Credentials 로드 (토큰 자동 발급용)
        InputStream credentialsStream;
        if (googleCredentialsJson != null && !googleCredentialsJson.isBlank()) {
            credentialsStream = new ByteArrayInputStream(googleCredentialsJson.getBytes(StandardCharsets.UTF_8));
        } else {
            credentialsStream = new FileInputStream(credentialsPath);
        }
        
        this.credentials = GoogleCredentials.fromStream(credentialsStream)
                .createScoped(Collections.singletonList("https://www.googleapis.com/auth/cloud-platform"));
    }

    /**
     * Vertex AI Ranking API 호출 메서드
     */
    public RankingApiDto.RankResponse rankDocuments(RankingApiDto.RankRequest requestDto) {
        try {
            // 구글 클라우드 액세스 토큰 갱신 및 획득
            credentials.refreshIfExpired();
            String accessToken = credentials.getAccessToken().getTokenValue();

            // HTTP 헤더 설정
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(accessToken);

            // 요청 바디(Entity) 구성
            HttpEntity<RankingApiDto.RankRequest> requestEntity = new HttpEntity<>(requestDto, headers);

            // REST POST 통신
            long startTime = System.currentTimeMillis();
            ResponseEntity<RankingApiDto.RankResponse> response = restTemplate.postForEntity(
                    endpointUrl,
                    requestEntity,
                    RankingApiDto.RankResponse.class
            );
            long latency = System.currentTimeMillis() - startTime;
            
            if (log.isDebugEnabled()) {
                log.debug("📊 [VertexRankingClient] Re-ranking 완료 | 응답시간: {}ms | 평가된 문서 수: {}", latency, requestDto.records().size());
            }

            return response.getBody();

        } catch (Exception e) {
            log.error("❌ [VertexRankingClient] Ranking API 호출 실패: {}", e.getMessage(), e);
            throw new RuntimeException("Re-ranking failed", e);
        }
    }
}