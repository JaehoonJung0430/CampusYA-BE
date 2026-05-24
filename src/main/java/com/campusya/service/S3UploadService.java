package com.campusya.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import java.io.InputStream;
import java.time.Duration;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3UploadService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${CLOUD_AWS_S3_BUCKET}")
    private String bucketName;

    @Value("${CLOUD_AWS_S3_PRIVATE_BUCKET}")
    private String privateBucketName;

    // 👇 [핵심] R2 조회용 퍼블릭 도메인 주입
    @Value("${R2_PUBLIC_DOMAIN}")
    private String r2PublicDomain;

    /**
     * R2에 파일을 업로드하고, 공용 접속 URL을 반환합니다.
     */
    public String uploadFile(MultipartFile file, String dirName) throws IOException {
        if (file.isEmpty()) {
            return null;
        }

        // 1. 파일명 중복 방지 (UUID 사용)
        String originalFileName = file.getOriginalFilename();
        String extension = "";
        if (originalFileName != null && originalFileName.contains(".")) {
            extension = originalFileName.substring(originalFileName.lastIndexOf("."));
        }
        // 예: profile/123e4567-e89b-....jpg
        String fileName = dirName + "/" + UUID.randomUUID() + extension;

        // 2. R2 업로드 요청 생성
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(fileName)
                .contentType(file.getContentType())
                .build();

        // 3. 업로드 실행
        s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

        // 4. [변경] R2 Public URL 직접 생성하여 반환
        // 예: https://pub-xxxxxx.r2.dev/profile/image.jpg
        String fileUrl = r2PublicDomain + "/" + fileName;
        
        log.info("File uploaded to R2: {}", fileUrl);
        return fileUrl;
    }

    /**
     * R2에서 파일을 삭제합니다.
     */
    public void deleteFile(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) {
            return;
        }

        try {
            // 1. URL에서 Key(파일명) 추출
            // R2 도메인 + "/" 길이를 계산해서 그 뒤의 문자열(Key)만 잘라냅니다.
            // 예: https://pub-xxx.r2.dev/post/img.jpg -> post/img.jpg
            String splitStr = r2PublicDomain + "/";
            if (!fileUrl.startsWith(splitStr)) {
                log.warn("삭제하려는 파일의 URL이 현재 설정된 R2 도메인과 다릅니다: {}", fileUrl);
                return;
            }
            
            String key = fileUrl.substring(splitStr.length());

            // 2. 삭제 요청 생성 및 실행
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
            log.info("File deleted from R2: {}", key);

        } catch (Exception e) {
            // 삭제 실패가 전체 로직을 망가뜨리지 않도록 로그만 남김
            log.error("R2 파일 삭제 실패: URL={}, Error={}", fileUrl, e.getMessage());
        }
    }

    /**
     * 프라이빗 버킷에 업로드 (학생증 등)
     * 퍼블릭 URL이 아닌, DB 저장용 '내부 Key 경로'만 반환합니다.
     */
    public String uploadPrivateFile(MultipartFile file, String dirName) throws IOException {
        if (file.isEmpty()) {
            return null;
        }

        String originalFileName = file.getOriginalFilename();
        String extension = (originalFileName != null && originalFileName.contains(".")) 
                ? originalFileName.substring(originalFileName.lastIndexOf(".")) : "";
                
        // 예: student-id/550e8400-e29b-41d4-a716-446655440000.jpg
        String key = dirName + "/" + UUID.randomUUID() + extension;

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(privateBucketName)
                .key(key)
                .contentType(file.getContentType())
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        
        log.info("Private file uploaded to R2: {}", key);
        return key; // 퍼블릭 URL이 아닌 Key를 반환!
    }

    /**
     * 프라이빗 파일 접근을 위한 3분짜리 임시 URL(Presigned URL) 생성
     */
    public String generatePresignedUrl(String key) {
        return generatePresignedUrl(key, Duration.ofMinutes(3));
    }

    /**
     * 프라이빗 파일 접근을 위한 임시 URL(Presigned URL) 생성 - 만료시간을 지정할 수 있음
     */
    public String generatePresignedUrl(String key, Duration duration) {
        if (key == null || key.isEmpty()) {
            return null;
        }

        try {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(privateBucketName)
                    .key(key)
                    .build();

            GetObjectPresignRequest getObjectPresignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(duration)
                    .getObjectRequest(getObjectRequest)
                    .build();

            PresignedGetObjectRequest presignedGetObjectRequest = s3Presigner.presignGetObject(getObjectPresignRequest);
            return presignedGetObjectRequest.url().toString();
            
        } catch (Exception e) {
            log.error("Presigned URL 생성 실패: Key={}, Error={}", key, e.getMessage());
            return null;
        }
    }

    // S3에서 파일을 InputStream으로 스트리밍 다운로드 (OOM 방지용)
    public InputStream downloadPrivateFileAsInputStream(String key) {
        if (key == null || key.isBlank()) return null;
        try {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(privateBucketName)
                    .key(key)
                    .build();
            // ResponseInputStream은 사용 후 반드시 close() 되어야 합니다.
            ResponseInputStream<GetObjectResponse> s3Object = s3Client.getObject(getObjectRequest);
            return s3Object;
        } catch (Exception e) {
            log.error("S3 파일 다운로드 스트림 열기 실패: Key={}, Error={}", key, e.getMessage());
            return null;
        }
    }
}