package com.campusya.service;

import com.campusya.dto.auth.EmailSendRequestDto;
import com.campusya.dto.auth.EmailVerifyRequestDto;

public interface AuthService {
    void sendVerificationEmail(EmailSendRequestDto dto);
    void verifyEmail(EmailVerifyRequestDto dto);
}