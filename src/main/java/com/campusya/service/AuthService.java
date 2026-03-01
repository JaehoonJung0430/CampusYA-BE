// src/main/java/com/campusya/service/AuthService.java
package com.campusya.service;

import com.campusya.dto.auth.*;

public interface AuthService {
    void sendVerificationEmail(EmailSendRequestDto dto);
    EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto);
    ProfileSetupResponseDto setupProfile(String token, ProfileSetupRequestDto dto);
    AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto, String ipAddress, String userAgent);
    AuthResponseDto login(LoginRequestDto dto);
    void logout();
    AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto);

    // -- [추가] 비밀번호 찾기 기능 -- //

    /**
     * 비밀번호 찾기 1단계: 인증번호 발송
     * @param dto (email)
     */
    void sendPasswordResetCode(PasswordResetCodeSendRequestDto dto);

    /**
     * 비밀번호 찾기 2단계: 인증번호 확인
     * @param dto (email, code)
     * @return 5분 유효한 비밀번호 재설정용 임시 토큰 (resetToken)
     */
    PasswordResetTokenResponseDto verifyPasswordResetCode(PasswordResetCodeVerifyRequestDto dto);

    /**
     * 비밀번호 찾기 3단계: 새 비밀번호로 재설정
     * @param bearerToken "Bearer {resetToken}"
     * @param dto (newPassword)
     */
    void resetPassword(String bearerToken, PasswordResetRequestDto dto);
}