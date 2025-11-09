// src/main/java/com/campusya/config/SecurityConfig.java
package com.campusya.config;

import com.campusya.config.jwt.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod; // 👈 [1. HttpMethod 임포트 추가]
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

        // 👈 [2. setAllowedOrigins -> setAllowedOriginPatterns로 변경]
        //    (이래야 와일드카드가 정상 작동합니다)
        config.setAllowedOriginPatterns(List.of(
                "https://*.app.github.dev", // Codespace 동적 URL
                "http://localhost:*",     // Flutter 로컬 동적 포트
                "http://127.0.0.1:*"      // Flutter 로컬 동적 포트
        ));
        
        // [3. setAllowedMethods에 "PUT" 추가 (게시글/프로필 수정용)]
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        
        // [4. setAllowedHeaders를 "*" (전체 허용)으로 변경 (더 안전함)]
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                
                .authorizeHttpRequests(auth -> auth
                        // 👈 [5. (가장 중요) 모든 OPTIONS 요청을 인증 없이 허용 (CORS Preflight 403 해결)]
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll() 
                        
                        .requestMatchers(
                                "/", // 헬스 체크
                                // Swagger (API 문서)
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                // 학교/캠퍼스/학과 정보 조회 (회원가입 시 필요)
                                "/schools/**", 
                                "/campuses/**",
                                // 인증 플로우
                                "/auth/login",
                                "/auth/refresh",
                                "/auth/email/send",
                                "/auth/email/verify",
                                "/auth/register/profile",
                                "/auth/register/info",
                                // 비밀번호 찾기 플로우
                                "/auth/password/send-code",
                                "/auth/password/verify-code",
                                "/auth/password/reset"
                        ).permitAll()
                        
                        // 위를 제외한 모든 요청은 인증 필요
                        .anyRequest().authenticated() 
                )
                
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}