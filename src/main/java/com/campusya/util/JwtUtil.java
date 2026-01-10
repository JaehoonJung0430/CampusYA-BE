// src/main/java/com/campusya/util/JwtUtil.java
package com.campusya.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;

@Component
public class JwtUtil {

    private final Key key;
    // 유효기간 설정
    private static final long REGISTRATION_TOKEN_EXPIRATION_TIME = 1000 * 60 * 10; // 10분
    private static final long PASSWORD_RESET_TOKEN_EXPIRATION_TIME = 1000 * 60 * 5; // 👈 [추가] 5분
    private static final long ACCESS_TOKEN_EXPIRATION_TIME = 1000 * 60 * 60; // 1시간
    private static final long REFRESH_TOKEN_EXPIRATION_TIME = 1000 * 60 * 60 * 24 * 7 * 4 * 6; // 6개월

    public JwtUtil(@Value("${JWT_SECRET_KEY}") String secretKey) {
        this.key = Keys.hmacShaKeyFor(secretKey.getBytes());
    }
    

    // 회원가입 진행용 임시 토큰 생성 (campusId 추가)
    public String createRegistrationToken(String email, Long campusId) {
        Claims claims = Jwts.claims().setSubject(email); // subject에 email 설정
        claims.put("campusId", campusId); // "campusId"라는 이름으로 추가 정보 저장

        return Jwts.builder()
                .setClaims(claims) // claims 설정
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + REGISTRATION_TOKEN_EXPIRATION_TIME))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * [추가] 비밀번호 재설정용 임시 토큰 생성
     * (인증번호 확인 후 5분간 유효)
     */
    public String createPasswordResetToken(String email) {
        // 이 토큰은 email 정보만 담고, 5분의 유효기간을 가집니다.
        return createToken(email, PASSWORD_RESET_TOKEN_EXPIRATION_TIME);
    }

    // Access Token 생성
    public String createAccessToken(String email) {
        return createToken(email, ACCESS_TOKEN_EXPIRATION_TIME);
    }

    // Refresh Token 생성
    public String createRefreshToken(String email) {
        return createToken(email, REFRESH_TOKEN_EXPIRATION_TIME);
    }

    // 토큰 생성 로직 (공통)
    private String createToken(String subject, long expirationTime) {
        return Jwts.builder()
                .setSubject(subject)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
    
    // 토큰에서 Claims 추출을 위한 private 메소드
    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    // 토큰에서 이메일(subject) 추출
    public String getEmailFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    // 토큰에서 campusId 추출
    public Long getCampusIdFromToken(String token) {
        // [수정] campusId가 없는 토큰(예: resetToken)에서 호출될 수 있으므로 null 체크 추가
        return parseClaims(token).get("campusId", Long.class);
    }

    // 토큰 유효성 검증
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            // 유효하지 않은 토큰(만료, 변조 등)일 경우 false 반환
            return false;
        }
    }
    
    // Authorization 헤더에서 "Bearer " 접두사 제거
    public String resolveToken(String bearerToken) {
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}