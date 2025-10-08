package com.campusya.service.impl;

import com.campusya.dto.auth.EmailSendRequestDto;
import com.campusya.dto.auth.EmailVerifyRequestDto;
import com.campusya.repository.school.SchoolEmailDomainRepository; // Repository 임포트
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AuthService;
import com.campusya.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import com.campusya.dto.auth.EmailVerifyResponseDto;
import com.campusya.util.JwtUtil;
import com.campusya.dto.auth.AdditionalInfoRequestDto;
import com.campusya.dto.auth.AuthResponseDto;
import com.campusya.dto.auth.ProfileSetupRequestDto;
import org.springframework.security.crypto.password.PasswordEncoder;


@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final SchoolEmailDomainRepository schoolEmailDomainRepository; // 의존성 주입 추가
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final RedisUtil redisUtil;
    private final JwtUtil jwtUtil;

    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String REG_PROFILE_PREFIX = "RegProfile_";

    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        String email = dto.email();
        Long campusId = dto.campusId();
        
        // 이메일을 @ 기준으로 분리
        String[] parts = email.split("@");
        if (parts.length != 2) {
            throw new IllegalArgumentException("유효하지 않은 이메일 형식입니다.");
        }
        String localPart = parts[0];
        String domain = parts[1];

        // 1. [추가] 선택한 캠퍼스에 유효한 이메일 도메인인지 확인
        if (!schoolEmailDomainRepository.existsByCampusIdAndDomain(campusId, domain)) {
            throw new IllegalArgumentException("선택한 캠퍼스에서 사용할 수 없는 이메일 도메인입니다.");
        }

        // 2. [수정] 이메일 ID(@ 앞부분) 중복 확인
        if (userRepository.existsByEmailStartsWith(localPart + "@")) {
            throw new IllegalArgumentException("이미 가입된 이메일 ID입니다.");
        }

        // 3. 인증번호 생성
        String authCode = createAuthCode();

        // 4. 이메일 발송
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("[CampusYa] 회원가입 이메일 인증번호입니다.");
        message.setText("인증번호: " + authCode);
        mailSender.send(message);

        // 5. Redis에 인증번호 저장 (유효시간 3분)
        redisUtil.setData(AUTH_CODE_PREFIX + email, authCode, 3);
    }

    @Override
    public EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto) { // 반환 타입 변경
        String email = dto.email();
        String providedCode = dto.code();
        String savedCode = redisUtil.getData(AUTH_CODE_PREFIX + email);

        if (savedCode == null) {
            throw new IllegalArgumentException("인증번호가 만료되었거나 유효하지 않습니다.");
        }
        if (!savedCode.equals(providedCode)) {
            throw new IllegalArgumentException("인증번호가 일치하지 않습니다.");
        }

        redisUtil.deleteData(AUTH_CODE_PREFIX + email);

        // 인증 성공 시, 회원가입 진행용 토큰 생성
        String registrationToken = jwtUtil.createRegistrationToken(email);

        return EmailVerifyResponseDto.builder()
                .registrationToken(registrationToken)
                .build();
    }

    // 6자리 랜덤 인증번호 생성 메소드
    private String createAuthCode() {
        try {
            SecureRandom random = SecureRandom.getInstanceStrong();
            int num = random.nextInt(900000) + 100000; // 100000 ~ 999999
            return String.valueOf(num);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to create auth code", e);
        }
    }

    @Override
    public void setupProfile(String bearerToken, ProfileSetupRequestDto dto) {
        // 1. "Bearer " 접두사 제거
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }

        // 2. 토큰에서 이메일 추출
        String email = jwtUtil.getEmailFromToken(token);

        // 3. 닉네임 중복 확인
        if (userRepository.existsByNickname(dto.nickname())) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        // 4. 비밀번호 암호화
        String encodedPassword = passwordEncoder.encode(dto.password());

        // 5. Redis에 프로필 정보 임시 저장 (유효 시간 10분)
        // 나중에 최종 회원가입 시 이 정보를 사용합니다.
        String profileData = dto.nickname() + ":" + encodedPassword; // 닉네임과 비밀번호를 ":"로 구분하여 저장
        redisUtil.setData(REG_PROFILE_PREFIX + email, profileData, 10);
    }

    @Override
    public AuthResponseDto completeRegistration(String token, AdditionalInfoRequestDto dto) {
        // TODO: 토큰 검증, 이메일 추출, Redis에서 프로필 정보 가져오기, DB에 최종 저장, JWT 발급
        return null;
    }
}