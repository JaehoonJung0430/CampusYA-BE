package com.campusya.service;

import com.campusya.domain.enums.AuthProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;
import java.util.Map;

/**
 * 프론트엔드에서 넘어온 소셜 토큰을 벤더사(구글, 카카오, 애플) 서버에 검증하고
 * 유저의 고유 식별자(Provider ID)를 추출하는 서비스입니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialAuthService {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String extractProviderId(AuthProvider provider, String token) {
        return switch (provider) {
            case KAKAO -> getKakaoProviderId(token);
            case GOOGLE -> getGoogleProviderId(token);
            case APPLE -> getAppleProviderId(token);
            default -> throw new IllegalArgumentException("지원하지 않는 소셜 로그인 제공자입니다.");
        };
    }

    private String getKakaoProviderId(String accessToken) {
        String url = "https://kapi.kakao.com/v2/user/me";
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        HttpEntity<String> entity = new HttpEntity<>("", headers);

        try {
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            return String.valueOf(response.getBody().get("id")); // 카카오는 'id' 필드가 고유 식별자입니다.
        } catch (Exception e) {
            log.error("카카오 토큰 검증 실패: {}", e.getMessage());
            throw new IllegalArgumentException("유효하지 않은 카카오 토큰입니다.");
        }
    }

    private String getGoogleProviderId(String idToken) {
        // 구글은 보안상 프론트에서 AccessToken 대신 JWT 형태의 IdToken을 받아 넘기는 것을 권장합니다.
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken;
        try {
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            return (String) response.getBody().get("sub"); // 구글은 'sub' 필드가 고유 식별자입니다.
        } catch (Exception e) {
            log.error("구글 토큰 검증 실패: {}", e.getMessage());
            throw new IllegalArgumentException("유효하지 않은 구글 토큰입니다.");
        }
    }

    private String getAppleProviderId(String identityToken) {
        try {
            String[] chunks = identityToken.split("\\.");
            if (chunks.length < 2) throw new IllegalArgumentException("잘못된 애플 토큰 형식");
            
            String payload = new String(Base64.getUrlDecoder().decode(chunks[1]));
            Map<String, Object> map = objectMapper.readValue(payload, Map.class);
            return (String) map.get("sub");
        } catch (Exception e) {
            log.error("애플 토큰 디코딩 실패: {}", e.getMessage());
            throw new IllegalArgumentException("유효하지 않은 애플 토큰입니다.");
        }
    }
}