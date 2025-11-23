package com.campusya;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling
public class CampusYaApplication {

    public static void main(String[] args) {
        Dotenv dotenv = Dotenv.load();

        // 👇 .env 파일의 모든 변수들을 시스템 속성으로 설정합니다.
        // 이 중에서 GOOGLE_APPLICATION_CREDENTIALS가 가장 중요합니다.
        dotenv.entries().forEach(entry -> System.setProperty(entry.getKey(), entry.getValue()));
        
        SpringApplication.run(CampusYaApplication.class, args);
    }
}