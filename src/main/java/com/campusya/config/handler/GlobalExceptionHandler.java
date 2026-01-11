package com.campusya.config.handler;

import com.campusya.dto.ErrorResponseDto;
import com.google.genai.errors.ApiException;
import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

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
     * 429 Too Many Requests: 비즈니스 로직상 토큰 한도 초과 (IllegalStateException)
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponseDto> handleIllegalStateException(IllegalStateException e) {
        if (e.getMessage() != null && e.getMessage().contains("토큰")) {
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

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponseDto> handlePropertyReferenceException(PropertyReferenceException e) {
        log.warn("Invalid Sort Property: {}", e.getMessage());
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("INVALID_SORT_PROPERTY")
                .message("유효하지 않은 정렬 기준입니다: " + e.getPropertyName())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponseDto> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("Parameter Type Mismatch: {}", e.getMessage());
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("INVALID_PARAMETER_TYPE")
                .message("요청 파라미터의 타입이 올바르지 않습니다: " + e.getName())
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    // --- [Google Gen AI SDK Exception Handlers] ---

    /**
     * ClientException: 4xx 에러 (Bad Request, Quota Exceeded 등)
     * 메시지 내용을 분석하여 429와 400을 구분합니다.
     */
    @ExceptionHandler(ClientException.class)
    public ResponseEntity<ErrorResponseDto> handleGenAiClientException(ClientException e) {
        log.warn("GenAI Client Error: {}", e.getMessage());

        // 쿼타 초과 관련 메시지가 포함된 경우 429 처리
        String message = e.getMessage().toLowerCase();
        if (message.contains("quota") || message.contains("limit") || message.contains("too many requests")) {
            ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                    .errorCode("AI_QUOTA_EXCEEDED")
                    .message("AI 사용량이 일시적으로 많아 처리할 수 없습니다.")
                    .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.TOO_MANY_REQUESTS);
        }

        // 그 외에는 잘못된 요청(400)으로 처리
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("AI_INVALID_REQUEST")
                .message("AI 요청 처리 중 오류가 발생했습니다. (Client Error)")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    /**
     * ServerException: 5xx 에러 (Internal Error, Service Unavailable)
     */
    @ExceptionHandler(ServerException.class)
    public ResponseEntity<ErrorResponseDto> handleGenAiServerException(ServerException e) {
        log.error("GenAI Server Error: {}", e.getMessage());
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("AI_SERVER_BUSY")
                .message("AI 서버가 일시적으로 응답하지 않습니다. 잠시 후 다시 시도해주세요.")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.SERVICE_UNAVAILABLE);
    }

    /**
     * ApiException: GenAI SDK의 최상위 예외
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponseDto> handleGenAiGeneralException(ApiException e) {
        log.error("GenAI General API Error: {}", e.getMessage(), e);
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("AI_SERVICE_ERROR")
                .message("AI 서비스 연결 중 알 수 없는 오류가 발생했습니다.")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // --------------------------------------

    /**
     * 415 Unsupported Media Type
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponseDto> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException e) {
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("INVALID_MEDIA_TYPE")
                .message("지원하지 않는 Content-Type 입니다.")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    /**
     * 413 Payload Too Large: 파일 업로드 용량 초과
     * Spring의 MaxUploadSizeExceededException을 잡습니다.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponseDto> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        log.warn("File Upload Size Exceeded: {}", e.getMessage());
        ErrorResponseDto errorResponse = ErrorResponseDto.builder()
                .errorCode("FILE_SIZE_EXCEEDED")
                .message("파일 크기가 허용된 한도를 초과했습니다. (최대 10MB)")
                .build();
        return new ResponseEntity<>(errorResponse, HttpStatus.PAYLOAD_TOO_LARGE);
    }

    /**
     * 500 Internal Server Error: 예상치 못한 모든 에러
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