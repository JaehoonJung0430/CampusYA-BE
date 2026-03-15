package com.campusya.util;

import com.campusya.domain.enums.AuthProvider;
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
    private static final long PASSWORD_RESET_TOKEN_EXPIRATION_TIME = 1000 * 60 * 5; // 5분
    // 소셜 로그인 후 미가입 유저가 학교 인증을 완료할 때까지의 여유 시간 (30분)
    private static final long SOCIAL_REGISTRATION_TOKEN_EXPIRATION_TIME = 1000 * 60 * 30;
    private static final long ACCESS_TOKEN_EXPIRATION_TIME = 1000 * 60 * 60; // 1시간
    private static final long REFRESH_TOKEN_EXPIRATION_TIME = 1000L * 60 * 60 * 24 * 7 * 4 * 6; // 6개월

    public JwtUtil(@Value("${JWT_SECRET_KEY}") String secretKey) {
        this.key = Keys.hmacShaKeyFor(secretKey.getBytes());
    }

    /**
     * 소셜 로그인 후 '미가입 유저'에게 발급하는 임시 토큰
     * 학교 이메일 인증 단계로 넘어갈 때 사용됩니다.
     */
    public String createSocialRegistrationToken(AuthProvider provider, String providerId) {
        Claims claims = Jwts.claims().setSubject("SOCIAL_TEMP"); // 아직 이메일이 없으므로 임시 식별자 사용
        claims.put("provider", provider.name());
        claims.put("providerId", providerId);

        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + SOCIAL_REGISTRATION_TOKEN_EXPIRATION_TIME))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 학교 이메일 인증 통과 후, 프로필 설정을 위해 발급하는 토큰 (소셜 정보 병합)
     */
    public String createRegistrationToken(String email, Long campusId, AuthProvider provider, String providerId) {
        Claims claims = Jwts.claims().setSubject(email);
        claims.put("campusId", campusId);
        // 소셜 정보가 없다면 기본값 LOCAL 할당
        claims.put("provider", provider != null ? provider.name() : AuthProvider.LOCAL.name());
        if (providerId != null) {
            claims.put("providerId", providerId);
        }

        return Jwts.builder()
                .setClaims(claims)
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
        return parseClaims(token).get("campusId", Long.class);
    }

    /**
     * 토큰에서 로그인 제공자 추출 (없을 경우 일반 회원인 LOCAL 반환)
     */
    public AuthProvider getProviderFromToken(String token) {
        String providerStr = parseClaims(token).get("provider", String.class);
        return providerStr != null ? AuthProvider.valueOf(providerStr) : AuthProvider.LOCAL;
    }

    /**
     * 토큰에서 소셜 고유 ID 추출
     */
    public String getProviderIdFromToken(String token) {
        return parseClaims(token).get("providerId", String.class);
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            // 유효하지 않은 토큰(만료, 변조 등)일 경우 false 반환
            return false;
        }
    }

    public String resolveToken(String bearerToken) {
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}