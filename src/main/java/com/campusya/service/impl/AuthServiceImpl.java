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

@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final SchoolEmailDomainRepository schoolEmailDomainRepository; // 의존성 주입 추가
    private final JavaMailSender mailSender;
    private final RedisUtil redisUtil;

    private static final String AUTH_CODE_PREFIX = "AuthCode_";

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
    public void verifyEmail(EmailVerifyRequestDto dto) {
        // TODO: 인증번호 일치 여부 확인 로직 구현 (다음 단계)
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
}