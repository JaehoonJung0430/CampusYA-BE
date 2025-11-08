// src/main/java/com/campusya/service/impl/AuthServiceImpl.java
package com.campusya.service.impl;

// 👈 [수정] 필요한 DTO들을 모두 임포트합니다.
import com.campusya.dto.auth.*;
import com.campusya.repository.school.SchoolEmailDomainRepository;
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
import com.campusya.util.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.domain.school.Department;
import com.campusya.repository.school.CampusRepository;
import com.campusya.domain.enums.AccountStatus;
import java.util.Optional;
import com.campusya.domain.school.Campus;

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

    // --- Redis Key Prefixes --- //
    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String RESET_PW_CODE_PREFIX = "ResetPwCode_";
    private static final long DEFAULT_CODE_EXPIRATION_MIN = 3; // 3분
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    private static final String REFRESH_TOKEN_PREFIX = "RT_";
    
    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        // 1. 이메일 파싱 및 소문자 변환
        String email = dto.email().toLowerCase();
        Long campusId = dto.campusId();

        String[] parts = email.split("@");
        if (parts.length != 2) {
            throw new IllegalArgumentException("유효하지 않은 이메일 형식입니다.");
        }
        String localPart = parts[0]; // "c311158"
        String domain = parts[1];    // "g.hongik.ac.kr"

        // 2. 이메일 도메인 유효성 검사
        if (!schoolEmailDomainRepository.existsByCampusIdAndDomain(campusId, domain)) {
            throw new IllegalArgumentException("선택한 캠퍼스에서 사용할 수 없는 이메일 도메인입니다.");
        }

        // 3. [기존] '전체 이메일' 중복 검사
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent() && userOpt.get().getAccountStatus() != AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("이미 가입되었거나 사용 중인 이메일입니다.");
        }

        // 4. [신규] '학교' 내 '이메일 아이디(@ 앞부분)' 중복 검사
        Campus currentCampus = campusRepository.findById(campusId)
                .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다. ID: " + campusId));
        Long schoolId = currentCampus.getSchool().getId();
        
        String emailPrefix = localPart + "@";
        
        boolean isIdTakenByOther = userRepository.existsBySchoolIdAndEmailPrefixExcludingEmail(
                schoolId, 
                emailPrefix + "%",
                email
        );
        
        if (isIdTakenByOther) {
            throw new IllegalArgumentException("이미 해당 학교에 동일한 이메일 아이디가 존재합니다.");
        }

        // 5. [기존] 모든 중복 검사 통과
        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + email, redisValue, DEFAULT_CODE_EXPIRATION_MIN);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        // [수정] L(email);  <-- 이 라인이 삭제되었습니다.
        message.setSubject("[CampusYa] 회원가입 이메일 인증번호입니다.");
        message.setText("인증번호: " + authCode);
        mailSender.send(message);
    }

    @Override
    public EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto) {
        // 👈 [수정] 이메일을 소문자로 즉시 변환
        String email = dto.email().toLowerCase();
        String providedCode = dto.code();
        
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

        // (이제 'email' 변수는 항상 소문자)
        String registrationToken = jwtUtil.createRegistrationToken(email, campusId);

        return new EmailVerifyResponseDto(registrationToken);
    }

    // 6자리 랜덤 인증번호 생성 메소드 (공통)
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

        // (JWT에서 추출한 이메일은 verifyEmail에서 이미 소문자로 생성됨)
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);
        if (campusId == null) {
            throw new IllegalArgumentException("유효하지 않은 회원가입 토큰입니다.");
        }

        if (userRepository.existsByNickname(dto.nickname())) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        String encodedPassword = passwordEncoder.encode(dto.password());
        String profileData = dto.nickname() + ":" + encodedPassword;
        redisUtil.setData(REG_PROFILE_PREFIX + email, profileData, 10);
        
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(campusId)
                .orElseThrow(() -> new IllegalArgumentException("해당 캠퍼스의 캐릭터를 찾을 수 없습니다."));
        
        CharacterImage characterImage = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.HOME)
                .orElseThrow(() -> new IllegalArgumentException("캐릭터 이미지를 찾을 수 없습니다."));

        return new ProfileSetupResponseDto(dto.nickname(), characterImage.getImageUrl());
    }

    @Transactional 
    @Override
    public AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto) {
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }
        // (JWT에서 추출한 이메일은 verifyEmail에서 이미 소문자로 생성됨)
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);
        if (campusId == null) {
            throw new IllegalArgumentException("유효하지 않은 회원가입 토큰입니다.");
        }

        String profileData = redisUtil.getData(REG_PROFILE_PREFIX + email);
        if (profileData == null) {
            throw new IllegalArgumentException("프로필 정보가 만료되었거나 유효하지 않습니다. 프로필 설정부터 다시 진행해주세요.");
        }
        String[] parts = profileData.split(":");
        String nickname = parts[0];
        String encodedPassword = parts[1];

        Optional<User> existingUserOpt = userRepository.findByEmail(email);
        boolean isReactivated;
        User savedUser;

        if (existingUserOpt.isPresent()) {
            User userToRevive = existingUserOpt.get();
            if (userToRevive.getAccountStatus() != AccountStatus.WITHDRAWN) {
                throw new IllegalArgumentException("이미 가입된 활성 계정입니다.");
            }
            userToRevive.reRegister(nickname, encodedPassword, dto);
            savedUser = userToRevive; 
            isReactivated = true;

        } else {
            Campus campus = campusRepository.findById(campusId)
                    .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다."));

            User newUser = User.builder()
                    .email(email) // 👈 [핵심] DB에 소문자 이메일 저장
                    .nickname(nickname)
                    .password(encodedPassword)
                    .campus(campus)
                    .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .userType(dto.userType())
                    .entranceYear(dto.entranceYear())
                    .grade(dto.grade())
                    .enrollmentStatus(dto.enrollmentStatus())
                    .build();
            savedUser = userRepository.save(newUser);
            isReactivated = false;
        }

        userDepartmentRepository.deleteAllByUser(savedUser);
        
        dto.departments().forEach(deptInfo -> {
            Department department = departmentRepository.findById(deptInfo.departmentId())
                    .orElseThrow(() -> new IllegalArgumentException("학과 정보를 찾을 수 없습니다. ID: " + deptInfo.departmentId()));
            
            UserDepartment userDepartment = UserDepartment.builder()
                    .user(savedUser)
                    .department(department)
                    .id(new UserDepartmentId(savedUser.getId(), department.getId(), deptInfo.majorType()))
                    .build();
            userDepartmentRepository.save(userDepartment);
        });

        redisUtil.deleteData(REG_PROFILE_PREFIX + email);

        // (이메일이 소문자이므로, 생성되는 토큰도 소문자 이메일을 subject로 가짐)
        String accessToken = jwtUtil.createAccessToken(email);
        String refreshToken = jwtUtil.createRefreshToken(email);

        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(isReactivated)
                .build();
    }

    @Override
    @Transactional(readOnly = true) 
    public AuthResponseDto login(LoginRequestDto dto) {
        // 👈 [수정] 이메일을 소문자로 즉시 변환
        String email = dto.email().toLowerCase();
        
        // (DB에는 이미 소문자 이메일만 저장되어 있으므로 조회가 잘 됨)
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));
        
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
             throw new IllegalArgumentException("탈퇴한 계정입니다.");
        }

        if (!passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        // (user.getEmail()은 DB에서 온 소문자 이메일)
        String accessToken = jwtUtil.createAccessToken(user.getEmail());
        String refreshToken = jwtUtil.createRefreshToken(user.getEmail());

        redisUtil.setData(REFRESH_TOKEN_PREFIX + user.getEmail(), refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(false) 
                .build();
    }

    @Override
    public void logout() {
        // (SecurityContext의 email은 login/registration에서 생성된
        //  소문자 이메일 기반 토큰에서 오므로 이미 소문자임)
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }

    @Override
    public AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto) {
        String refreshToken = dto.refreshToken();

        if (refreshToken == null || !jwtUtil.validateToken(refreshToken)) {
            throw new IllegalArgumentException("유효하지 않은 RefreshToken 입니다.");
        }

        // (토큰 subject는 이미 소문자)
        String email = jwtUtil.getEmailFromToken(refreshToken);

        String savedRefreshToken = redisUtil.getData(REFRESH_TOKEN_PREFIX + email);
        if (savedRefreshToken == null || !savedRefreshToken.equals(refreshToken)) {
            throw new IllegalArgumentException("로그아웃되었거나 유효하지 않은 RefreshToken 입니다.");
        }

        String newAccessToken = jwtUtil.createAccessToken(email);
        String newRefreshToken = jwtUtil.createRefreshToken(email);

        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, newRefreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .isReactivated(false)
                .build();
    }


    // ----------------------------------------------------------------- //
    // ------------------ [추가] 비밀번호 찾기 기능 구현 ------------------- //
    // ----------------------------------------------------------------- //

    @Override
    public void sendPasswordResetCode(PasswordResetCodeSendRequestDto dto) {
        // 👈 [수정] 이메일을 소문자로 즉시 변환
        String email = dto.email().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("이미 탈퇴한 계정입니다.");
        }
        
        String authCode = createAuthCode();
        redisUtil.setData(RESET_PW_CODE_PREFIX + email, authCode, DEFAULT_CODE_EXPIRATION_MIN);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("[CampusYa] 비밀번호 재설정 인증번호입니다.");
        message.setText("인증번호: " + authCode);
        mailSender.send(message);
    }

    @Override
    public PasswordResetTokenResponseDto verifyPasswordResetCode(PasswordResetCodeVerifyRequestDto dto) {
        // 👈 [수정] 이메일을 소문자로 즉시 변환
        String email = dto.email().toLowerCase();
        String providedCode = dto.code();

        String savedCode = redisUtil.getData(RESET_PW_CODE_PREFIX + email);
        if (savedCode == null) {
            throw new IllegalArgumentException("인증번호가 만료되었거나 유효하지 않습니다.");
        }

        if (!savedCode.equals(providedCode)) {
            throw new IllegalArgumentException("인증번호가 일치하지 않습니다.");
        }

        redisUtil.deleteData(RESET_PW_CODE_PREFIX + email);

        // (이메일이 소문자이므로, 생성되는 토큰도 소문자 이메일을 subject로 가짐)
        String resetToken = jwtUtil.createPasswordResetToken(email);
        
        return new PasswordResetTokenResponseDto(resetToken);
    }

    @Override
    public void resetPassword(String bearerToken, PasswordResetRequestDto dto) {
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰이거나 만료되었습니다.");
        }
        
        // (토큰 subject는 이미 소문자)
        String email = jwtUtil.getEmailFromToken(token);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("탈퇴한 계정은 비밀번호를 변경할 수 없습니다.");
        }

        String newEncodedPassword = passwordEncoder.encode(dto.newPassword());
        user.updatePassword(newEncodedPassword);
        
        // (이미 소문자)
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }
}