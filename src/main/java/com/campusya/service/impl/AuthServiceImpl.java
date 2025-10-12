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
import org.springframework.security.core.context.SecurityContextHolder;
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

import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.dto.auth.ProfileSetupResponseDto;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.auth.AuthResponseDto;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.domain.school.Department;
import com.campusya.repository.school.CampusRepository;
import com.campusya.dto.auth.LoginRequestDto;
import com.campusya.dto.auth.TokenRefreshRequestDto;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final CampusRepository campusRepository;
    private final SchoolEmailDomainRepository schoolEmailDomainRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final RedisUtil redisUtil;
    private final JwtUtil jwtUtil;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;

    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    private static final String REFRESH_TOKEN_PREFIX = "RT_";
    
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

        // 3. Redis에 인증번호와 캠퍼스 ID를 함께 저장 (예: "123456:1")
        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + dto.email(), redisValue, 3);

        // 4. 이메일 발송
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(dto.email());
        message.setSubject("[CampusYa] 회원가입 이메일 인증번호입니다.");
        message.setText("인증번호: " + authCode);
        mailSender.send(message);
    }

    @Override
    public EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto) {
        String email = dto.email();
        String providedCode = dto.code();
        
        // Redis에서 "인증번호:캠퍼스ID" 값을 조회
        String redisValue = redisUtil.getData(AUTH_CODE_PREFIX + email);

        if (redisValue == null) {
            throw new IllegalArgumentException("인증번호가 만료되었거나 유효하지 않습니다.");
        }

        String[] parts = redisValue.split(":");
        String savedCode = parts[0];
        Long campusId = Long.parseLong(parts[1]);

        if (!savedCode.equals(providedCode)) {
            throw new IllegalArgumentException("인증번호가 일치하지 않습니다.");
        }

        redisUtil.deleteData(AUTH_CODE_PREFIX + email);

        // 토큰 생성 시 email과 campusId를 함께 전달
        String registrationToken = jwtUtil.createRegistrationToken(email, campusId);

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
    public ProfileSetupResponseDto setupProfile(String bearerToken, ProfileSetupRequestDto dto) {
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }

        // 1. 토큰에서 이메일과 캠퍼스 ID 추출 (JwtUtil도 함께 수정 필요)
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token); // 👈 이런 메소드를 추가할 예정

        // 2. 닉네임 중복 확인
        if (userRepository.existsByNickname(dto.nickname())) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        // 3. 비밀번호 암호화 및 Redis에 임시 저장
        String encodedPassword = passwordEncoder.encode(dto.password());
        String profileData = dto.nickname() + ":" + encodedPassword;
        redisUtil.setData(REG_PROFILE_PREFIX + email, profileData, 10);
        
        // 4. 캠퍼스 ID로 캐릭터 이미지 조회
        // 캠퍼스에 캐릭터가 없거나, AI 타입 이미지가 없는 예외상황은 일단 생략
        Character character = characterRepository.findByCampusId(campusId)
                .orElseThrow(() -> new IllegalArgumentException("해당 캠퍼스의 캐릭터를 찾을 수 없습니다."));
        
        CharacterImage characterImage = characterImageRepository.findByCharacterAndType(character, CharacterImageType.HOME)
                .orElseThrow(() -> new IllegalArgumentException("캐릭터 이미지를 찾을 수 없습니다."));

        // 5. DTO에 담아 반환
        return ProfileSetupResponseDto.builder()
                .nickname(dto.nickname())
                .characterImageUrl(characterImage.getImageUrl())
                .build();
    }

     @Override
    public AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto) {
        // 1. 토큰 검증 및 이메일, 캠퍼스 ID 추출
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);

        // 2. Redis에서 임시 프로필 정보(닉네임, 암호화된 비밀번호) 가져오기
        String profileData = redisUtil.getData(REG_PROFILE_PREFIX + email);
        if (profileData == null) {
            throw new IllegalArgumentException("프로필 정보가 만료되었거나 유효하지 않습니다. 프로필 설정부터 다시 진행해주세요.");
        }
        String[] parts = profileData.split(":");
        String nickname = parts[0];
        String encodedPassword = parts[1];

        // 3. User 엔티티 생성
        User user = User.builder()
                .email(email)
                .nickname(nickname)
                .password(encodedPassword)
                .campus(campusRepository.findById(campusId).orElseThrow()) // campusId로 Campus 엔티티 조회
                .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                .userType(dto.userType())
                .entranceYear(dto.entranceYear())
                .enrollmentStatus(dto.enrollmentStatus())
                .build();

        // 4. DB에 User 저장
        User savedUser = userRepository.save(user);

        // 5. 선택한 학과 정보(UserDepartment) 생성 및 저장
        dto.departments().forEach(deptInfo -> {
            Department department = departmentRepository.findById(deptInfo.departmentId()).orElseThrow();
            UserDepartment userDepartment = UserDepartment.builder()
                    .user(savedUser)
                    .department(department)
                    .id(new UserDepartmentId(savedUser.getId(), department.getId(), deptInfo.majorType()))
                    .build();
            userDepartmentRepository.save(userDepartment);
        });

        // 6. Redis에서 임시 프로필 정보 삭제
        redisUtil.deleteData(REG_PROFILE_PREFIX + email);

        // 7. 최종 로그인 토큰(Access, Refresh) 발급
        String accessToken = jwtUtil.createAccessToken(email);
        String refreshToken = jwtUtil.createRefreshToken(email);

        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    @Override
    public AuthResponseDto login(LoginRequestDto dto) {
        // 1. 이메일로 사용자 조회
        User user = userRepository.findByEmail(dto.email())
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        // 2. 비밀번호 일치 여부 확인
        // dto.password() : 사용자가 입력한 평문 비밀번호
        // user.getPassword() : DB에 저장된 암호화된 비밀번호
        if (!passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        // 3. 로그인 성공 시, 새로운 Access/Refresh Token 발급
        String accessToken = jwtUtil.createAccessToken(user.getEmail());
        String refreshToken = jwtUtil.createRefreshToken(user.getEmail());

        redisUtil.setData(REFRESH_TOKEN_PREFIX + user.getEmail(), refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    @Override
    public void logout() {
        // 1. 현재 로그인한 사용자의 이메일(ID) 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. Redis에서 해당 사용자의 RefreshToken 삭제
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }

    @Override
    public AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto) {
        String refreshToken = dto.refreshToken();

        // 1. RefreshToken 유효성 검증 (만료, 변조 등)
        if (refreshToken == null || !jwtUtil.validateToken(refreshToken)) {
            throw new IllegalArgumentException("유효하지 않은 RefreshToken 입니다.");
        }

        // 2. 토큰에서 사용자 이메일 추출
        String email = jwtUtil.getEmailFromToken(refreshToken);

        // 3. Redis에 저장된 RefreshToken과 일치하는지 확인
        String savedRefreshToken = redisUtil.getData(REFRESH_TOKEN_PREFIX + email);
        if (savedRefreshToken == null || !savedRefreshToken.equals(refreshToken)) {
            throw new IllegalArgumentException("로그아웃되었거나 유효하지 않은 RefreshToken 입니다.");
        }

        // 4. 새로운 AccessToken과 RefreshToken 발급 (Refresh Token Rotation)
        String newAccessToken = jwtUtil.createAccessToken(email);
        String newRefreshToken = jwtUtil.createRefreshToken(email);

        // 5. Redis에 새로운 RefreshToken 저장
        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, newRefreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .build();
    }
}