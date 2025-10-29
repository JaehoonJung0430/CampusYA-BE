package com.campusya.config.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * AI 토큰 한도 초과 시 발생하는 예외를 처리합니다.
     * (IllegalStateException)
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalStateException(IllegalStateException e) {
        // "일일 토큰 사용량을 모두 소진했습니다." 메시지를 포함하는지 확인
        if (e.getMessage().contains("토큰")) {
            // 429: Too Many Requests (너무 많은 요청/한도 초과)
            return new ResponseEntity<>(
                    Map.of("error", e.getMessage()),
                    HttpStatus.TOO_MANY_REQUESTS
            );
        }

        // 그 외 다른 IllegalStateException은 일반 400 에러로 처리
        return new ResponseEntity<>(
                Map.of("error", e.getMessage()),
                HttpStatus.BAD_REQUEST
        );
    }
    
    // TODO: 나중에 다른 예외들(IllegalArgumentException 등)도 이곳에서 함께 처리하면
    // 사용자에게 500 에러 대신 깔끔한 JSON 응답을 보낼 수 있습니다.
}