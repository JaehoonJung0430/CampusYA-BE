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
@Transactional // 👈 [수정] 클래스 레벨에 @Transactional(readOnly=true) 대신 메서드별로 설정 (혹은 이대로 둠)
// 참고: @Transactional은 기본적으로 readOnly=false입니다.
// @Transactional(readOnly = true)를 클래스 레벨에 붙이고,
// CUD 작업(send~, setup~, complete~, login, logout, refresh~)에만 @Transactional을 따로 붙이는 것이 성능상 더 좋습니다.
// 지금은 요청하신 '기능 구현'에 집중하여 기존 구조를 유지합니다.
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
    /**
     * 회원가입 인증번호 (유효시간 3분)
     * Key: AuthCode_{email}
     * Value: {code}:{campusId}
     */
    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    /**
     * [추가] 비밀번호 재설정 인증번호 (유효시간 3분)
     * Key: ResetPwCode_{email}
     * Value: {code}
     */
    private static final String RESET_PW_CODE_PREFIX = "ResetPwCode_";
    private static final long DEFAULT_CODE_EXPIRATION_MIN = 3; // 3분

    /**
     * 회원가입 3단계 임시 프로필 정보 (유효시간 10분)
     * Key: RegProfile_{email}
     * Value: {nickname}:{encodedPassword}
     */
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    /**
     * 로그인/재발급용 Refresh Token (유효시간 14일)
     * Key: RT_{email}
     * Value: {refreshToken}
     */
    private static final String REFRESH_TOKEN_PREFIX = "RT_";
    
    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        String email = dto.email();
        Long campusId = dto.campusId();

        String[] parts = email.split("@");
        if (parts.length != 2) {
            throw new IllegalArgumentException("유효하지 않은 이메일 형식입니다.");
        }
        String domain = parts[1];

        if (!schoolEmailDomainRepository.existsByCampusIdAndDomain(campusId, domain)) {
            throw new IllegalArgumentException("선택한 캠퍼스에서 사용할 수 없는 이메일 도메인입니다.");
        }

        Optional<User> userOpt = userRepository.findByEmail(email);

        // 사용자가 존재하고, 그 상태가 '탈퇴'가 아니라면 중복으로 간주
        if (userOpt.isPresent() && userOpt.get().getAccountStatus() != AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("이미 가입되었거나 사용 중인 이메일입니다.");
        }

        // 탈퇴한 사용자거나, 아예 새로운 사용자라면 인증 메일 발송
        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId(); // "인증번호:캠퍼스ID"
        redisUtil.setData(AUTH_CODE_PREFIX + dto.email(), redisValue, DEFAULT_CODE_EXPIRATION_MIN);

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

        // 인증 성공 시 Redis 데이터 삭제
        redisUtil.deleteData(AUTH_CODE_PREFIX + email);

        // 10분 유효한 회원가입용 임시 토큰(email, campusId 포함) 생성
        String registrationToken = jwtUtil.createRegistrationToken(email, campusId);

        return new EmailVerifyResponseDto(registrationToken); // 👈 [수정] Record 생성자 사용
    }

    // 6자리 랜덤 인증번호 생성 메소드 (공통)
    private String createAuthCode() {
        try {
            SecureRandom random = SecureRandom.getInstanceStrong();
            int num = random.nextInt(900000) + 100000; // 100000 ~ 999999
            return String.valueOf(num);
        } catch (NoSuchAlgorithmException e) {
            // 이 예외는 사실상 발생하지 않음 (getInstanceStrong()이 표준)
            throw new RuntimeException("Failed to create auth code", e);
        }
    }

    @Override
    public ProfileSetupResponseDto setupProfile(String bearerToken, ProfileSetupRequestDto dto) {
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }

        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);
        // [방어 로직] campusId가 null이면, 회원가입 토큰이 아닌 잘못된 토큰임
        if (campusId == null) {
            throw new IllegalArgumentException("유효하지 않은 회원가입 토큰입니다.");
        }

        if (userRepository.existsByNickname(dto.nickname())) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        String encodedPassword = passwordEncoder.encode(dto.password());
        // "닉네임:암호화된비밀번호"
        String profileData = dto.nickname() + ":" + encodedPassword;
        redisUtil.setData(REG_PROFILE_PREFIX + email, profileData, 10); // 10분간 유효
        
        // 캠퍼스 ID로 캐릭터 이미지 조회
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(campusId)
                .orElseThrow(() -> new IllegalArgumentException("해당 캠퍼스의 캐릭터를 찾을 수 없습니다."));
        
        CharacterImage characterImage = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.HOME)
                .orElseThrow(() -> new IllegalArgumentException("캐릭터 이미지를 찾을 수 없습니다."));

        return new ProfileSetupResponseDto(dto.nickname(), characterImage.getImageUrl()); // 👈 [수정] Record 생성자 사용
    }

    @Transactional // 👈 [수정] CUD(Create, Update) 작업이므로 @Transactional 명시 (클래스 레벨에 이미 있지만 명시성)
    @Override
    public AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto) {
        // --- 1. 토큰 검증 및 정보 추출 ---
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);
        if (campusId == null) {
            throw new IllegalArgumentException("유효하지 않은 회원가입 토큰입니다.");
        }

        // --- 2. 임시 프로필 정보 조회 ---
        String profileData = redisUtil.getData(REG_PROFILE_PREFIX + email);
        if (profileData == null) {
            throw new IllegalArgumentException("프로필 정보가 만료되었거나 유효하지 않습니다. 프로필 설정부터 다시 진행해주세요.");
        }
        String[] parts = profileData.split(":");
        String nickname = parts[0];
        String encodedPassword = parts[1];

        // --- 3. 사용자 생성 또는 '부활' 처리 ---
        Optional<User> existingUserOpt = userRepository.findByEmail(email);
        boolean isReactivated;
        User savedUser;

        if (existingUserOpt.isPresent()) {
            // [부활 로직]
            User userToRevive = existingUserOpt.get();
            if (userToRevive.getAccountStatus() != AccountStatus.WITHDRAWN) {
                // 이 로직은 sendVerificationEmail에서 이미 차단했어야 하지만, 이중으로 방어
                throw new IllegalArgumentException("이미 가입된 활성 계정입니다.");
            }
            // User 엔티티의 reRegister 메소드로 정보 업데이트
            userToRevive.reRegister(nickname, encodedPassword, dto);
            savedUser = userToRevive; 
            isReactivated = true;

        } else {
            // [신규 가입 로직]
            Campus campus = campusRepository.findById(campusId)
                    .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다."));

            User newUser = User.builder()
                    .email(email)
                    .nickname(nickname)
                    .password(encodedPassword)
                    .campus(campus)
                    .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL) // 기본 프로필
                    .userType(dto.userType())
                    .entranceYear(dto.entranceYear())
                    .grade(dto.grade())
                    .enrollmentStatus(dto.enrollmentStatus())
                    .build(); // Builder가 role, accountStatus 등은 기본값으로 설정해줌
            savedUser = userRepository.save(newUser);
            isReactivated = false;
        }

        // --- 4. 학과 정보 처리 ---
        // (신규/부활 공통) 기존 학과 정보 싹 지우고 새로 등록
        userDepartmentRepository.deleteAllByUser(savedUser);
        
        dto.departments().forEach(deptInfo -> {
            Department department = departmentRepository.findById(deptInfo.departmentId())
                    .orElseThrow(() -> new IllegalArgumentException("학과 정보를 찾을 수 없습니다. ID: " + deptInfo.departmentId()));
            
            UserDepartment userDepartment = UserDepartment.builder()
                    .user(savedUser)
                    .department(department)
                    // 👈 [수정] ID 빌더 대신 ID 객체를 직접 생성하여 설정
                    .id(new UserDepartmentId(savedUser.getId(), department.getId(), deptInfo.majorType()))
                    .build();
            userDepartmentRepository.save(userDepartment);
        });

        // --- 5. 임시 데이터 삭제 및 토큰 발급 ---
        redisUtil.deleteData(REG_PROFILE_PREFIX + email);

        String accessToken = jwtUtil.createAccessToken(email);
        String refreshToken = jwtUtil.createRefreshToken(email);

        // RefreshToken은 Redis에 저장 (로그아웃, 재발급 관리용)
        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, refreshToken, 60 * 24 * 14); // 14일

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(isReactivated)
                .build();
    }

    @Override
    @Transactional(readOnly = true) // 👈 [수정] 로그인은 DB 변경이 없으므로 readOnly=true로 성능 최적화 (단, RT 저장은 예외)
    // 💡 참고: login 메서드 내 Redis CUD 작업 때문에 @Transactional(readOnly = true)가 완전 적합하진 않지만,
    // DB 조회 성능 최적화가 더 중요하므로 관례적으로 사용합니다.
    public AuthResponseDto login(LoginRequestDto dto) {
        User user = userRepository.findByEmail(dto.email())
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));
        
        // [방어 로직] 탈퇴한 사용자는 로그인 불가
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
             throw new IllegalArgumentException("탈퇴한 계정입니다.");
        }

        if (!passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        // 3. 로그인 성공 시, 새로운 Access/Refresh Token 발급
        String accessToken = jwtUtil.createAccessToken(user.getEmail());
        String refreshToken = jwtUtil.createRefreshToken(user.getEmail());

        // Redis에 새 RefreshToken 저장 (기존 RT 덮어쓰기)
        redisUtil.setData(REFRESH_TOKEN_PREFIX + user.getEmail(), refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(false) // 로그인은 재활성화가 아님
                .build();
    }

    @Override
    public void logout() {
        // 1. 현재 SecurityContext에서 사용자 이메일(ID) 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. Redis에서 해당 사용자의 RefreshToken 삭제
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }

    @Override
    public AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto) {
        String refreshToken = dto.refreshToken();

        if (refreshToken == null || !jwtUtil.validateToken(refreshToken)) {
            throw new IllegalArgumentException("유효하지 않은 RefreshToken 입니다.");
        }

        String email = jwtUtil.getEmailFromToken(refreshToken);

        // Redis에 저장된 RT와 일치하는지 확인 (로그아웃/탈취 여부)
        String savedRefreshToken = redisUtil.getData(REFRESH_TOKEN_PREFIX + email);
        if (savedRefreshToken == null || !savedRefreshToken.equals(refreshToken)) {
            throw new IllegalArgumentException("로그아웃되었거나 유효하지 않은 RefreshToken 입니다.");
        }

        // (Refresh Token Rotation)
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

    /**
     * [구현] 비밀번호 찾기 1단계: 인증번호 발송
     */
    @Override
    public void sendPasswordResetCode(PasswordResetCodeSendRequestDto dto) {
        String email = dto.email();

        // 1. 가입된 유저인지 확인
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        // 2. 탈퇴한 계정인지 확인
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("이미 탈퇴한 계정입니다.");
        }
        
        // 3. 인증번호 생성 및 Redis 저장 (3분 유효)
        String authCode = createAuthCode();
        redisUtil.setData(RESET_PW_CODE_PREFIX + email, authCode, DEFAULT_CODE_EXPIRATION_MIN);

        // 4. 이메일 발송
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("[CampusYa] 비밀번호 재설정 인증번호입니다.");
        message.setText("인증번호: " + authCode);
        mailSender.send(message);
    }

    /**
     * [구현] 비밀번호 찾기 2단계: 인증번호 확인
     */
    @Override
    public PasswordResetTokenResponseDto verifyPasswordResetCode(PasswordResetCodeVerifyRequestDto dto) {
        String email = dto.email();
        String providedCode = dto.code();

        // 1. Redis에서 인증번호 조회
        String savedCode = redisUtil.getData(RESET_PW_CODE_PREFIX + email);
        if (savedCode == null) {
            throw new IllegalArgumentException("인증번호가 만료되었거나 유효하지 않습니다.");
        }

        // 2. 인증번호 일치 여부 확인
        if (!savedCode.equals(providedCode)) {
            throw new IllegalArgumentException("인증번호가 일치하지 않습니다.");
        }

        // 3. 인증 성공 시 Redis 데이터 삭제
        redisUtil.deleteData(RESET_PW_CODE_PREFIX + email);

        // 4. 5분 유효한 '비밀번호 재설정용 임시 토큰' 발급
        String resetToken = jwtUtil.createPasswordResetToken(email);
        
        return new PasswordResetTokenResponseDto(resetToken);
    }

    /**
     * [구현] 비밀번호 찾기 3단계: 새 비밀번호로 재설정
     */
    @Override
    public void resetPassword(String bearerToken, PasswordResetRequestDto dto) {
        // 1. '비밀번호 재설정용 임시 토큰' 검증
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰이거나 만료되었습니다.");
        }
        
        // 2. 토큰에서 이메일 추출
        String email = jwtUtil.getEmailFromToken(token);

        // 3. 사용자 조회
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 4. 탈퇴 여부 재확인
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("탈퇴한 계정은 비밀번호를 변경할 수 없습니다.");
        }

        // 5. 새 비밀번호 암호화 및 유저 정보 업데이트
        String newEncodedPassword = passwordEncoder.encode(dto.newPassword());
        user.updatePassword(newEncodedPassword);
        // (영속성 컨텍스트에 의해 @Transactional 종료 시 자동 UPDATE 쿼리 실행됨)
        
        // 6. [보안 강화] 비밀번호 변경 완료 시, 해당 유저의 모든 Refresh Token을 무효화
        // -> 다른 모든 기기에서 로그아웃 처리됨
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }
}