package com.campusya;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class CampusYaApplication {

	public static void main(String[] args) {
		SpringApplication.run(CampusYaApplication.class, args);
	}

}
