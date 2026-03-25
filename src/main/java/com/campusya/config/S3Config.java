package com.campusya.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI; // 👈 추가된 import

@Configuration
public class S3Config {

    // 👇 [변경] .env의 R2 관련 키 이름으로 변경
    @Value("${CLOUD_AWS_REGION_STATIC}")
    private String region;

    @Value("${CLOUD_AWS_CREDENTIALS_ACCESS-KEY}")
    private String accessKey;

    @Value("${CLOUD_AWS_CREDENTIALS_SECRET-KEY}")
    private String secretKey;

    // 👇 [신규] R2 Endpoint 주입
    @Value("${CLOUD_AWS_S3_ENDPOINT}")
    private String endpoint;

    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)
                ))
                // 👇 [핵심] AWS 주소 대신 Cloudflare R2 주소로 강제 변경
                .endpointOverride(URI.create(endpoint))
                // R2 호환성을 위해 Path Style Access 강제 설정 (필수)
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    @Bean
    public S3Presigner s3Presigner() {
        return S3Presigner.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)
                ))
                .endpointOverride(URI.create(endpoint)) // R2 엔드포인트 덮어쓰기
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }
}