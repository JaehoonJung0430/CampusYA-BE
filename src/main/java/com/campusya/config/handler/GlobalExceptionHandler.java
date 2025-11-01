package com.campusya.config.handler;

import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import org.slf4j.Logger; // 👈 [추가] Logger 임포트
import org.slf4j.LoggerFactory; // 👈 [추가] Logger 임포트
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // 👇 [추가] 서버 로그에 에러를 기록하기 위한 Logger
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 400 Bad Request: 잘못된 요청 값
     * (예: "이미 신고한 콘텐츠입니다.", "해당 게시글을 찾을 수 없습니다.")
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgumentException(IllegalArgumentException e) {
        return new ResponseEntity<>(
                Map.of("error", e.getMessage()),
                HttpStatus.BAD_REQUEST // 400
        );
    }

    /**
     * 403 Forbidden: 접근 권한이 없는 경우
     * (예: "게시글을 수정할 권한이 없습니다.")
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDeniedException(AccessDeniedException e) {
        return new ResponseEntity<>(
                Map.of("error", e.getMessage()),
                HttpStatus.FORBIDDEN // 403
        );
    }

    /**
     * 429 Too Many Requests: AI 토큰 한도 초과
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
     * 503 Service Unavailable: AI 서버 과부하
     */
    @ExceptionHandler(ServerException.class)
    public ResponseEntity<Map<String, String>> handleGeminiServerException(ServerException e) {
        return new ResponseEntity<>(
                Map.of("error", "AI 서버가 일시적으로 응답하지 않습니다. 잠시 후 다시 시도해주세요."),
                HttpStatus.SERVICE_UNAVAILABLE // 503
        );
    }

    /**
     * 400 Bad Request: AI 클라이언트 에러 (예: 잘못된 모델)
     */
    @ExceptionHandler(ClientException.class)
    public ResponseEntity<Map<String, String>> handleGeminiClientException(ClientException e) {
        return new ResponseEntity<>(
                Map.of("error", "AI 요청 처리 중 오류가 발생했습니다: " + e.getMessage()),
                HttpStatus.BAD_REQUEST // 400
        );
    }

    /**
     * [추가] 500 Internal Server Error: 위에서 잡지 못한 모든 예상치 못한 에러
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneralException(Exception e) {
        // 👇 [중요] 개발자가 원인을 파악할 수 있도록, 서버 로그에는 전체 에러 내용을 기록합니다.
        log.error("예상치 못한 에러가 발생했습니다: {}", e.getMessage(), e);
        
        // 🙋‍♂️ 사용자에게는 간단한 메시지만 보냅니다.
        return new ResponseEntity<>(
                Map.of("error", "알 수 없는 오류가 발생했습니다. 관리자에게 문의하세요."),
                HttpStatus.INTERNAL_SERVER_ERROR // 500
        );
    }
}