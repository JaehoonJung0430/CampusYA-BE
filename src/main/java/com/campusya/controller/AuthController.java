// src/main/java/com/campusya/controller/AuthController.java
package com.campusya.controller;

import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.auth.*;
import com.campusya.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@Tag(name = "Auth", description = "회원가입, 로그인, 인증 등 계정 관리 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    // --- [1] 회원가입 --- //

    @Operation(summary = "회원가입 1단계: 학교 이메일 인증번호 발송", description = "학교 이메일로 6자리 인증번호를 발송합니다. (유효시간 3분)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증번호 발송 성공"),
            @ApiResponse(responseCode = "400", description = "이미 가입된 활성 계정이거나, 사용할 수 없는 이메일 도메인인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/email/send")
    public ResponseEntity<Void> sendVerificationEmail(@RequestBody @Validated EmailSendRequestDto dto) {
        authService.sendVerificationEmail(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "회원가입 2단계: 이메일 인증번호 확인", description = "사용자가 입력한 인증번호가 유효한지 확인합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증 성공. 응답 body에 다음 단계를 위한 10분 유효한 'registrationToken'이 포함됩니다."),
            @ApiResponse(responseCode = "400", description = "인증번호가 만료되었거나 일치하지 않는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/email/verify")
    public ResponseEntity<EmailVerifyResponseDto> verifyEmail(@RequestBody @Validated EmailVerifyRequestDto dto) {
        EmailVerifyResponseDto response = authService.verifyEmail(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "회원가입 3단계: 프로필 설정", description = "닉네임, 비밀번호를 설정합니다. Authorization 헤더에 2단계에서 받은 'registrationToken'을 Bearer 토큰으로 포함해야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "프로필 설정 성공. 응답 body에 다음 단계를 위한 캐릭터 정보가 포함됩니다."),
            @ApiResponse(responseCode = "400", description = "닉네임 중복 또는 유효하지 않은 토큰", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/register/profile")
    public ResponseEntity<ProfileSetupResponseDto> setupProfile(
            @RequestHeader("Authorization")
            @Parameter(hidden = true) // 👈 [수정]
            String token,
            @RequestBody @Validated ProfileSetupRequestDto dto) {
        
        ProfileSetupResponseDto response = authService.setupProfile(token, dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "회원가입 4단계: 추가 정보 입력 (최종)", description = "학년, 재학 상태, 학과 등 추가 정보를 입력하고 약관에 동의하여 회원가입을 완료합니다. Authorization 헤더에 'registrationToken'을 Bearer 토큰으로 포함해야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "회원가입 최종 성공. 응답 body에 즉시 로그인 가능한 'accessToken'과 'refreshToken', 그리고 재가입 여부('isReactivated')가 포함됩니다."),
            @ApiResponse(responseCode = "400", description = "프로필 정보가 만료(10분)되었거나, 잘못된 학과 ID를 보낸 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/register/info")
    public ResponseEntity<AuthResponseDto> completeRegistration(
            HttpServletRequest request, // 👈 [추가] 클라이언트 IP 및 User-Agent 추출용
            @RequestHeader("Authorization")
            @Parameter(hidden = true)
            String token,
            @RequestBody @Validated AdditionalInfoRequestDto dto) {

        // IP 추출 로직 (프록시 환경 고려)
        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        // User-Agent 추출
        String userAgent = request.getHeader("User-Agent");

        // authService.completeRegistration 에 ipAddress와 userAgent 파라미터 추가 전달
        AuthResponseDto response = authService.completeRegistration(token, dto, ipAddress, userAgent);
        return ResponseEntity.ok(response);
    }

    // --- [2] 로그인 / 로그아웃 / 토큰 재발급 --- //

    @Operation(summary = "로그인", description = "이메일과 비밀번호로 로그인하여 토큰을 발급받습니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "로그인 성공. 'accessToken'과 'refreshToken' 반환"),
            @ApiResponse(responseCode = "400", description = "가입되지 않은 이메일이거나 비밀번호가 틀린 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@RequestBody @Validated LoginRequestDto dto) {
        AuthResponseDto response = authService.login(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "로그아웃", description = "서버(Redis)에 저장된 사용자의 RefreshToken을 삭제합니다. (AccessToken은 만료 시점까지 유효할 수 있음)")
    @ApiResponse(responseCode = "200", description = "로그아웃 성공")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        authService.logout();
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "토큰 재발급", description = "유효한 RefreshToken을 사용하여 만료된 AccessToken을 재발급받습니다. (Refresh Token Rotation 적용)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "토큰 재발급 성공. 새로운 'accessToken'과 'refreshToken' 반환"),
            @ApiResponse(responseCode = "400", description = "유효하지 않거나 만료/로그아웃 처리된 RefreshToken인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> refreshAccessToken(@RequestBody @Validated TokenRefreshRequestDto dto) {
        AuthResponseDto response = authService.refreshAccessToken(dto);
        return ResponseEntity.ok(response);
    }


    // --- [3] (신규) 비밀번호 찾기 --- //

    @Operation(summary = "비밀번호 찾기 1단계: 인증번호 발송", description = "가입된 이메일로 6자리 인증번호를 발송합니다. (유효시간 3분)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증번호 발송 성공"),
            @ApiResponse(responseCode = "400", description = "가입되지 않은 이메일이거나, 탈퇴한 계정인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/password/send-code")
    public ResponseEntity<Void> sendPasswordResetCode(@RequestBody @Validated PasswordResetCodeSendRequestDto dto) {
        authService.sendPasswordResetCode(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "비밀번호 찾기 2단계: 인증번호 확인", description = "이메일과 인증번호를 확인하여, 3단계를 위한 '비밀번호 재설정 토큰(resetToken)'을 발급합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증 성공. 응답 body에 5분 유효한 'resetToken'이 포함됩니다."),
            @ApiResponse(responseCode = "400", description = "인증번호가 만료되었거나 일치하지 않는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/password/verify-code")
    public ResponseEntity<PasswordResetTokenResponseDto> verifyPasswordResetCode(@RequestBody @Validated PasswordResetCodeVerifyRequestDto dto) {
        PasswordResetTokenResponseDto response = authService.verifyPasswordResetCode(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "비밀번호 찾기 3단계: 새 비밀번호 재설정", 
            description = "Authorization 헤더에 2단계에서 받은 'resetToken'을 Bearer 토큰으로 포함하여, 새 비밀번호를 설정합니다."
                        + "\n\n**[중요]** 성공(200 OK) 시, 보안을 위해 해당 계정은 모든 기기에서 자동 로그아웃 처리됩니다."
                        + "\n\n**[Front-End]** 이 API가 성공하면, 사용자를 '로그인 페이지'로 반드시 리다이렉트시켜야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "비밀번호 재설정 성공. (모든 기기에서 로그아웃 처리됨)"),
            @ApiResponse(responseCode = "400", description = "토큰이 만료/무효화되었거나, 새 비밀번호가 유효성 검사에 실패한 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(
            @RequestHeader("Authorization")
            @Parameter(hidden = true) // 👈 (여기도 적용된 상태 유지)
            String bearerToken,
            @RequestBody @Validated PasswordResetRequestDto dto) {
        
        authService.resetPassword(bearerToken, dto);
        return ResponseEntity.ok().build();
    }

}