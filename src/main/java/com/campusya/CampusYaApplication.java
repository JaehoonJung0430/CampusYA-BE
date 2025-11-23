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
        // 1. .env 파일 로드 (배포 환경 등 파일이 없으면 무시하도록 설정)
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();

        // 2. .env 내용을 시스템 속성으로 설정
        dotenv.entries().forEach(entry -> System.setProperty(entry.getKey(), entry.getValue()));
        
        SpringApplication.run(CampusYaApplication.class, args);
    }
}