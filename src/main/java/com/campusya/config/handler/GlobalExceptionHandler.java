package com.campusya.config.handler;

import com.campusya.dto.ErrorResponseDto; // 👈 ErrorResponseDto 임포트
import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.HttpMediaTypeNotSupportedException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 400 Bad Request: @Validated 유효성 검사 실패
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDto> handleValidationExceptions(MethodArgumentNotValidException e) {
        String firstErrorMessage = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .findFirst()
                .orElse("알 수 없는 유효성 검사 오류입니다.");

        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("VALIDATION_FAILED")
                .message(firstErrorMessage)
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * 400 Bad Request: 서비스 로직 상의 잘못된 요청 값
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponseDto> handleIllegalArgumentException(IllegalArgumentException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("ILLEGAL_ARGUMENT")
                .message(e.getMessage())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * 403 Forbidden: 접근 권한이 없는 경우
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponseDto> handleAccessDeniedException(AccessDeniedException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("ACCESS_DENIED")
                .message(e.getMessage())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.FORBIDDEN);
    }

    /**
     * 429 Too Many Requests: AI 토큰 한도 초과
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponseDto> handleIllegalStateException(IllegalStateException e) {
        if (e.getMessage().contains("토큰")) {
            ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                    .errorCode("TOKEN_LIMIT_EXCEEDED")
                    .message(e.getMessage())
                    .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.TOO_MANY_REQUESTS);
        }
        
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("ILLEGAL_STATE")
                .message(e.getMessage())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }
    
    /**
     * 503 Service Unavailable: AI 서버 과부하
     */
    @ExceptionHandler(ServerException.class)
    public ResponseEntity<ErrorResponseDto> handleGeminiServerException(ServerException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("AI_SERVER_ERROR")
                .message("AI 서버가 일시적으로 응답하지 않습니다. 잠시 후 다시 시도해주세요.")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.SERVICE_UNAVAILABLE);
    }

    /**
     * 400 Bad Request: AI 클라이언트 에러 (예: 잘못된 모델)
     */
    @ExceptionHandler(ClientException.class)
    public ResponseEntity<ErrorResponseDto> handleGeminiClientException(ClientException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("AI_CLIENT_ERROR")
                .message("AI 요청 처리 중 오류가 발생했습니다: " + e.getMessage())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * 415 Unsupported Media Type: 잘못된 Content-Type
     * (예: multipart/form-data가 필요한 API에 application/json을 보낸 경우)
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponseDto> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("INVALID_MEDIA_TYPE")
                .message("지원하지 않는 Content-Type 입니다. (Expected: " + e.getSupportedMediaTypes() + ")")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.UNSUPPORTED_MEDIA_TYPE); // 415
    }

    /**
     * 500 Internal Server Error: 위에서 잡지 못한 모든 예상치 못한 에러
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleGeneralException(Exception e) {
        log.error("예상치 못한 에러가 발생했습니다: {}", e.getMessage(), e);
        
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("INTERNAL_SERVER_ERROR")
                .message("알 수 없는 오류가 발생했습니다. 관리자에게 문의하세요.")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}