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

    /**
     * [추가] 1. CORS 설정 Bean
     * 프론트엔드(예: localhost:3000)에서 오는 API 요청을 허용합니다.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        
        // 👈 [중요] 프론트엔드 개발 서버 주소입니다.
        // 나중에 실제 서비스 도메인(예: "https://campusya.com")을 추가해야 합니다.
        config.setAllowedOrigins(List.of("http://localhost:3000", "http://localhost:5173"));
        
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
                // [수정] 2. CORS 설정을 Spring Security에 적용합니다.
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // [수정] 3. '누구나 접근 가능'한 경로들을 정리합니다.
                        .requestMatchers(
                                "/", // 👈 헬스 체크 경로
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/schools/**",
                                "/auth/**" // 👈 /auth/login, /auth/register 등을 모두 포함
                        ).permitAll()
                        .requestMatchers(
                                "/users/**",
                                "/ai/**",
                                "/home/**",
                                "/reports/**",
                                "/posts/**",
                                "/boards/**",
                                "/comments/**"
                        ).authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}