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
    public ResponseEntity<Void> setupProfile(
            @RequestHeader("Authorization") String token,
            @RequestBody @Validated ProfileSetupRequestDto dto) {
        
        authService.setupProfile(token, dto);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/register/info")
    public ResponseEntity<AuthResponseDto> completeRegistration(
            @RequestHeader("Authorization") String token,
            @RequestBody @Validated AdditionalInfoRequestDto dto) {

        // TODO: AuthResponseDto response = authService.completeRegistration(token, dto);
        // return ResponseEntity.ok(response);
        return null;
    }
}