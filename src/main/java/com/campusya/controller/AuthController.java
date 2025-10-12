package com.campusya.controller;

import com.campusya.dto.auth.EmailSendRequestDto;
import com.campusya.dto.auth.EmailVerifyRequestDto;
import com.campusya.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.campusya.dto.auth.EmailVerifyResponseDto;
import com.campusya.dto.auth.AdditionalInfoRequestDto;
import com.campusya.dto.auth.AuthResponseDto;
import com.campusya.dto.auth.ProfileSetupRequestDto;
import org.springframework.web.bind.annotation.RequestHeader;
import com.campusya.dto.auth.ProfileSetupResponseDto;
import com.campusya.dto.auth.LoginRequestDto;
import com.campusya.dto.auth.TokenRefreshRequestDto;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/email/send")
    public ResponseEntity<Void> sendVerificationEmail(@RequestBody @Validated EmailSendRequestDto dto) {
        authService.sendVerificationEmail(dto);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/email/verify")
    public ResponseEntity<EmailVerifyResponseDto> verifyEmail(@RequestBody @Validated EmailVerifyRequestDto dto) { // 반환 타입 변경
        EmailVerifyResponseDto response = authService.verifyEmail(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/register/profile")
    public ResponseEntity<ProfileSetupResponseDto> setupProfile(
            @RequestHeader("Authorization") String token,
            @RequestBody @Validated ProfileSetupRequestDto dto) {
        
        ProfileSetupResponseDto response = authService.setupProfile(token, dto); // 👈 서비스 호출 및 결과 받기
        return ResponseEntity.ok(response); // 👈 결과 반환
    }

     @PostMapping("/register/info")
    public ResponseEntity<AuthResponseDto> completeRegistration(
            @RequestHeader("Authorization") String token,
            @RequestBody @Validated AdditionalInfoRequestDto dto) {

        AuthResponseDto response = authService.completeRegistration(token, dto); // 👈 주석 해제 및 연결
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@RequestBody @Validated LoginRequestDto dto) {
        AuthResponseDto response = authService.login(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        authService.logout();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> refreshAccessToken(@RequestBody @Validated TokenRefreshRequestDto dto) {
        AuthResponseDto response = authService.refreshAccessToken(dto);
        return ResponseEntity.ok(response);
    }
}