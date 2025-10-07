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
        // .env 파일의 변수들을 시스템 속성(System Properties)으로 설정합니다.
        System.setProperty("DB_URL", dotenv.get("DB_URL"));
        System.setProperty("DB_USER", dotenv.get("DB_USER"));
        System.setProperty("DB_PASSWORD", dotenv.get("DB_PASSWORD"));

		
		SpringApplication.run(CampusYaApplication.class, args);
	}

}
