package com.campusya.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${app.url}")
    private String appUrl;

    @Bean
    public OpenAPI openAPI() {
        // 1. JWT 인증 방식을 정의합니다. (SecurityScheme)
        SecurityScheme bearerAuth = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .in(SecurityScheme.In.HEADER)
                .name("Authorization");

        // 2. API 문서 전체에 JWT 인증이 필요할 수 있음을 명시합니다. (SecurityRequirement)
        SecurityRequirement securityRequirement = new SecurityRequirement().addList("bearerAuth");

        return new OpenAPI()
                .info(new Info()
                        .title("CampusYA API")
                        .description("CampusYA MVP 프로젝트 API 명세서입니다.")
                        .version("v1.0.0"))
                .servers(List.of(new Server().url(appUrl)))
                // 3. 위에서 정의한 보안 설정을 Components와 Security에 추가합니다.
                .components(new Components().addSecuritySchemes("bearerAuth", bearerAuth))
                .addSecurityItem(securityRequirement);
    }
}
