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
import org.springframework.http.HttpStatus;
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

    // --- [신규] 소셜 로그인 --- //
    
    @Operation(summary = "소셜 로그인 (구글, 카카오, 애플)", description = "프론트엔드에서 발급받은 소셜 토큰을 전달하여 로그인을 수행합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "로그인 성공 (기존 가입 유저)"),
            @ApiResponse(responseCode = "202", description = "신규 소셜 유저 (응답 바디의 socialRegistrationToken을 들고 학교 인증 단계로 진입)")
    })
    @PostMapping("/social/login")
    public ResponseEntity<SocialLoginResponseDto> socialLogin(@RequestBody @Validated SocialLoginRequestDto dto) {
        SocialLoginResponseDto response = authService.socialLogin(dto);
        
        // isRegistered 플래그에 따라 상태 코드를 다르게 내려주어 프론트엔드 라우팅을 돕습니다.
        if (response.isRegistered()) {
            return ResponseEntity.ok(response); // 기존 회원: 200 OK
        } else {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response); // 신규 회원: 202 Accepted
        }
    }

    // --- [1] 회원가입 --- //

    @Operation(summary = "회원가입 1단계: 학교 이메일 인증번호 발송", description = "학교 이메일로 6자리 인증번호를 발송합니다. (소셜 가입자인 경우 헤더에 socialRegistrationToken을 포함합니다)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증번호 발송 성공"),
            @ApiResponse(responseCode = "400", description = "이미 가입된 계정이거나, 사용할 수 없는 도메인인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/email/send")
    public ResponseEntity<Void> sendVerificationEmail(
            @RequestHeader(value = "Authorization", required = false) @Parameter(hidden = true) String bearerToken,
            @RequestBody @Validated EmailSendRequestDto dto) {
        authService.sendVerificationEmail(bearerToken, dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "회원가입 2단계: 이메일 인증번호 확인", description = "사용자가 입력한 인증번호가 유효한지 확인합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "인증 성공. 응답에 10분 유효한 'registrationToken' 포함"),
            @ApiResponse(responseCode = "400", description = "인증번호가 만료되었거나 일치하지 않는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/email/verify")
    public ResponseEntity<EmailVerifyResponseDto> verifyEmail(
            @RequestHeader(value = "Authorization", required = false) @Parameter(hidden = true) String bearerToken,
            @RequestBody @Validated EmailVerifyRequestDto dto) {
        EmailVerifyResponseDto response = authService.verifyEmail(bearerToken, dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "회원가입 3단계: 프로필 설정", description = "닉네임, 비밀번호를 설정합니다. Authorization 헤더에 'registrationToken'을 포함합니다. (소셜 가입은 비밀번호를 받지 않습니다)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "프로필 설정 성공"),
            @ApiResponse(responseCode = "400", description = "닉네임 중복 또는 비밀번호 누락(일반 가입 시)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/register/profile")
    public ResponseEntity<ProfileSetupResponseDto> setupProfile(
            @RequestHeader("Authorization") @Parameter(hidden = true) String token,
            @RequestBody @Validated ProfileSetupRequestDto dto) {
        
        ProfileSetupResponseDto response = authService.setupProfile(token, dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "회원가입 4단계: 추가 정보 입력 (최종)", description = "추가 정보를 입력하고 회원가입을 완료합니다. Authorization 헤더에 'registrationToken'을 포함합니다.\n🚨 주의: Request Body의 agreedTermIds에는 반드시 'SIGN_UP(회원가입)' 카테고리의 필수 약관 ID가 포함되어야 합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "회원가입 최종 성공. 'accessToken' 반환"),
            @ApiResponse(responseCode = "400", description = "토큰 만료 또는 정보 부족 (필수 약관 누락 등)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/register/info")
    public ResponseEntity<AuthResponseDto> completeRegistration(
            HttpServletRequest request, 
            @RequestHeader("Authorization") @Parameter(hidden = true) String token,
            @RequestBody @Validated AdditionalInfoRequestDto dto) {

        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        String userAgent = request.getHeader("User-Agent");

        AuthResponseDto response = authService.completeRegistration(token, dto, ipAddress, userAgent);
        return ResponseEntity.ok(response);
    }

    // --- [2] 로그인 / 로그아웃 / 토큰 재발급 --- //

    @Operation(summary = "일반 이메일 로그인", description = "이메일과 비밀번호로 로그인하여 토큰을 발급받습니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "로그인 성공"),
            @ApiResponse(responseCode = "400", description = "가입되지 않은 이메일, 혹은 소셜 가입자 이메일인 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@RequestBody @Validated LoginRequestDto dto) {
        AuthResponseDto response = authService.login(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "로그아웃", description = "서버(Redis)에 저장된 사용자의 RefreshToken을 삭제합니다.")
    @ApiResponse(responseCode = "200", description = "로그아웃 성공")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        authService.logout();
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "토큰 재발급", description = "유효한 RefreshToken을 사용하여 만료된 AccessToken을 재발급받습니다. (Refresh Token Rotation 적용)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "토큰 재발급 성공"),
            @ApiResponse(responseCode = "400", description = "유효하지 않거나 만료된 RefreshToken", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> refreshAccessToken(@RequestBody @Validated TokenRefreshRequestDto dto) {
        AuthResponseDto response = authService.refreshAccessToken(dto);
        return ResponseEntity.ok(response);
    }

    // --- [3] 비밀번호 찾기 (일반 유저 전용) --- //

    @Operation(summary = "비밀번호 찾기 1단계: 인증번호 발송", description = "일반 로그인 가입자에 한하여 이메일로 6자리 인증번호를 발송합니다.")
    @PostMapping("/password/send-code")
    public ResponseEntity<Void> sendPasswordResetCode(@RequestBody @Validated PasswordResetCodeSendRequestDto dto) {
        authService.sendPasswordResetCode(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "비밀번호 찾기 2단계: 인증번호 확인", description = "이메일과 인증번호를 확인하여, 'resetToken'을 발급합니다.")
    @PostMapping("/password/verify-code")
    public ResponseEntity<PasswordResetTokenResponseDto> verifyPasswordResetCode(@RequestBody @Validated PasswordResetCodeVerifyRequestDto dto) {
        PasswordResetTokenResponseDto response = authService.verifyPasswordResetCode(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "비밀번호 찾기 3단계: 새 비밀번호 재설정", description = "Authorization 헤더에 'resetToken'을 포함하여, 새 비밀번호를 설정합니다.")
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(
            @RequestHeader("Authorization") @Parameter(hidden = true) String bearerToken,
            @RequestBody @Validated PasswordResetRequestDto dto) {
        
        authService.resetPassword(bearerToken, dto);
        return ResponseEntity.ok().build();
    }
}