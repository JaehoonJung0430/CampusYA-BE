package com.campusya;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class CampusYaApplication {

	public static void main(String[] args) {
		// .env 파일을 못읽어오는 문제 해결을 위해 명시적으로 처리.
        Dotenv dotenv = Dotenv.load();
        // .env 파일의 모든 변수들을 시스템 속성으로 설정합니다.
		System.setProperty("DB_URL", dotenv.get("DB_URL"));
		System.setProperty("DB_USER", dotenv.get("DB_USER"));
		System.setProperty("DB_PASSWORD", dotenv.get("DB_PASSWORD"));
		System.setProperty("GMAIL_USER", dotenv.get("GMAIL_USER"));
		System.setProperty("GMAIL_PASSWORD", dotenv.get("GMAIL_PASSWORD"));
		System.setProperty("REDIS_HOST", dotenv.get("REDIS_HOST"));
		System.setProperty("REDIS_PORT", dotenv.get("REDIS_PORT"));
		System.setProperty("REDIS_PASSWORD", dotenv.get("REDIS_PASSWORD"));
		System.setProperty("JWT_SECRET_KEY", dotenv.get("JWT_SECRET_KEY"));
		
		SpringApplication.run(CampusYaApplication.class, args);
	}

}
