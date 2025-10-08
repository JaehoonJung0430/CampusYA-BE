package com.campusya.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    // application.yml에서 app.url 값을 읽어옵니다.
    @Value("${app.url}")
    private String appUrl;

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusYa API")
                        .description("CampusYa MVP 프로젝트 API 명세서입니다.")
                        .version("v1.0.0"))
                .servers(List.of(new Server().url(appUrl)));
    }
}