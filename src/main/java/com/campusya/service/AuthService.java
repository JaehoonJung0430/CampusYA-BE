package com.campusya.service;

import com.campusya.dto.auth.*;

public interface AuthService {
    // 소셜 로그인
    SocialLoginResponseDto socialLogin(SocialLoginRequestDto dto);

    // 소셜/일반 유저의 토큰 정보를 확인하기 위해 파라미터에 bearerToken 추가
    void sendVerificationEmail(String bearerToken, EmailSendRequestDto dto);
    EmailVerifyResponseDto verifyEmail(String bearerToken, EmailVerifyRequestDto dto);

    ProfileSetupResponseDto setupProfile(String token, ProfileSetupRequestDto dto);
    AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto, String ipAddress, String userAgent);
    AuthResponseDto login(LoginRequestDto dto);
    void logout();
    AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto);

    void sendPasswordResetCode(PasswordResetCodeSendRequestDto dto);
    PasswordResetTokenResponseDto verifyPasswordResetCode(PasswordResetCodeVerifyRequestDto dto);
    void resetPassword(String bearerToken, PasswordResetRequestDto dto);
}