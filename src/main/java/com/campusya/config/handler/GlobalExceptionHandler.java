package com.campusya.config.handler;

import com.google.genai.errors.ClientException; // 👈 Google API 에러 임포트
import com.google.genai.errors.ServerException; // 👈 Google API 에러 임포트
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * AI 토큰 한도 초과 시 발생하는 예외 (429)
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalStateException(IllegalStateException e) {
        if (e.getMessage().contains("토큰")) {
            return new ResponseEntity<>(
                    Map.of("error", e.getMessage()),
                    HttpStatus.TOO_MANY_REQUESTS // 429
            );
        }
        return new ResponseEntity<>(
                Map.of("error", e.getMessage()),
                HttpStatus.BAD_REQUEST // 400
        );
    }
    
    /**
     * [추가] Google Gemini 서버 측 에러 (503)
     * (예: 모델 과부하, "Please try again later.")
     */
    @ExceptionHandler(ServerException.class)
    public ResponseEntity<Map<String, String>> handleGeminiServerException(ServerException e) {
        return new ResponseEntity<>(
                Map.of("error", "AI 서버가 일시적으로 응답하지 않습니다. 잠시 후 다시 시도해주세요."),
                HttpStatus.SERVICE_UNAVAILABLE // 503
        );
    }

    /**
     * [추가] Google Gemini 클라이언트 측 에러 (4xx)
     * (예: 잘못된 모델 이름, 인증 실패 등)
     */
    @ExceptionHandler(ClientException.class)
    public ResponseEntity<Map<String, String>> handleGeminiClientException(ClientException e) {
        return new ResponseEntity<>(
                Map.of("error", "AI 요청 처리 중 오류가 발생했습니다: " + e.getMessage()),
                HttpStatus.BAD_REQUEST // 400
        );
    }
    
    // TODO: IllegalArgumentException(400), AccessDeniedException(403) 등 추가
}