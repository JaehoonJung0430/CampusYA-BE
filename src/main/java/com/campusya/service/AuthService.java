package com.campusya.service;

import com.campusya.dto.auth.EmailSendRequestDto;
import com.campusya.dto.auth.EmailVerifyRequestDto;
import com.campusya.dto.auth.EmailVerifyResponseDto;
import com.campusya.dto.auth.AdditionalInfoRequestDto;
import com.campusya.dto.auth.AuthResponseDto;
import com.campusya.dto.auth.ProfileSetupRequestDto;
import com.campusya.dto.auth.ProfileSetupResponseDto;
import com.campusya.dto.auth.LoginRequestDto;
import com.campusya.dto.auth.TokenRefreshRequestDto;

public interface AuthService {
    void sendVerificationEmail(EmailSendRequestDto dto);
    EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto);
    ProfileSetupResponseDto setupProfile(String token, ProfileSetupRequestDto dto);
    AuthResponseDto completeRegistration(String token, AdditionalInfoRequestDto dto);
    AuthResponseDto login(LoginRequestDto dto);
    void logout();
    AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto);
}