// src/main/java/com/campusya/config/SecurityConfig.java
package com.campusya.config;

import com.campusya.config.jwt.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        
        // 👈 [중요] GitHub Codespaces의 동적 URL 및 프론트 개발 서버 허용
        // [수정] 와일드카드(*)를 사용하여 Codespaces의 미리보기 URL을 허용합니다.
        // 나중에 실제 서비스 도메인(예: "https://campusya.com")을 추가해야 합니다.
        config.setAllowedOrigins(List.of(
                "https://crispy-computing-machine-4xjvx7r7v6xcqrq6-39469.app.github.dev",
                "http://localhost:3000",
                "http://127.0.0.1:3000",
                "http://localhost:39469",
                "http://localhost:5173",
                "https://*.app.github.dev"
        ));
        
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true); // 👈 인증 토큰을 주고받기 위해 필수
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config); // 모든 경로에 이 CORS 설정을 적용
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // [수정] 1. CORS 설정을 Spring Security에 적용
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                
                // CSRF, Session 비활성화
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                
                // [수정] 2. API 경로별 권한을 명시적으로 설정 (보안 강화)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                // --- 누구나 접근 가능 (Permit All) ---
                                "/", // 헬스 체크
                                // Swagger (API 문서)
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                // 학교/캠퍼스/학과 정보 조회 (회원가입 시 필요)
                                "/schools/**", 
                                "/campuses/**",
                                // 로그인
                                "/auth/login",
                                // 토큰 재발급
                                "/auth/refresh",
                                // 회원가입 플로우
                                "/auth/email/send",
                                "/auth/email/verify",
                                "/auth/register/profile",
                                "/auth/register/info",
                                // [추가] 비밀번호 찾기 플로우
                                "/auth/password/send-code",
                                "/auth/password/verify-code",
                                "/auth/password/reset"
                        ).permitAll()
                        
                        // --- 인증된 사용자만 접근 가능 (Authenticated) ---
                        // 👆 위에서 permitAll()로 지정된 경로를 제외한 "모든 요청"
                        // (예: /auth/logout, /users/**, /posts/** 등)
                        .anyRequest().authenticated() 
                )
                
                // 3. JWT 필터를 Spring Security 필터 체인에 추가
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}