package com.campusya.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class S3UploadService {

    private final S3Client s3Client;

    @Value("${AWS_S3_BUCKET_NAME}")
    private String bucketName;

    /**
     * S3에 파일을 업로드하고, 파일의 URL을 반환합니다.
     * @param file 업로드할 파일
     * @param dirName 버킷 내의 디렉토리 이름 (예: "profile", "post")
     * @return 업로드된 파일의 전체 URL
     * @throws IOException
     */
    public String uploadFile(MultipartFile file, String dirName) throws IOException {
        if (file.isEmpty()) {
            return null;
        }

        // 파일 이름이 중복되지 않도록 UUID를 사용
        String originalFileName = file.getOriginalFilename();
        String extension = "";
        if (originalFileName != null && originalFileName.contains(".")) {
            extension = originalFileName.substring(originalFileName.lastIndexOf("."));
        }
        String newFileName = dirName + "/" + UUID.randomUUID() + extension;

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(newFileName)
                .contentType(file.getContentType())
                .contentLength(file.getSize())
                .build();

        // 파일 업로드
        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(file.getBytes()));

        // 업로드된 파일의 URL 반환
        return s3Client.utilities().getUrl(builder -> builder.bucket(bucketName).key(newFileName)).toExternalForm();
    }

    /**
     * S3에서 파일을 삭제합니다.
     * @param fileUrl 삭제할 파일의 전체 URL
     */
    public void deleteFile(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) {
            return;
        }
        
        try {
            // URL에서 key(파일 경로) 추출 (버킷 이름 다음부터)
            String key = fileUrl.substring(fileUrl.indexOf(".com/") + 5);

            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
        } catch (Exception e) {
            // 파일 삭제에 실패하더라도, 로직을 중단시키지는 않음 (로그만 남김)
            System.err.println("S3 파일 삭제 실패: " + fileUrl + ", " + e.getMessage());
        }
    }
}