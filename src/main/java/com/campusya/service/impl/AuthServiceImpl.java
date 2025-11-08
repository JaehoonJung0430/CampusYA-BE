// src/main/java/com/campusya/service/impl/AuthServiceImpl.java
package com.campusya.service.impl;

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
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import java.util.Optional;
import com.campusya.domain.school.Campus;
import java.util.List;
import java.util.Objects;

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

        // 3. [로직 교체] '학교' 내 '이메일 아이디(@ 앞부분)' 중복 및 부활 검사
        Campus currentCampus = campusRepository.findById(campusId)
                .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다. ID: " + campusId));
        Long schoolId = currentCampus.getSchool().getId();
        String emailPrefix = localPart + "@"; // "c311158@"

        // 3a. 'c311158@'로 시작하는 모든 계정(활성, 탈퇴)을 조회
        List<User> existingUsers = userRepository.findAllBySchoolIdAndEmailPrefix(schoolId, emailPrefix + "%");

        if (!existingUsers.isEmpty()) {
            // 3b. [활성 계정 검사]
            // 조회된 계정 중 하나라도 '활성(WITHDRAWN이 아닌)' 상태인지 확인
            Optional<User> activeUser = existingUsers.stream()
                    .filter(u -> u.getAccountStatus() != AccountStatus.WITHDRAWN)
                    .findFirst();

            if (activeUser.isPresent()) {
                // (e.g., 'c311158@g.hongik.ac.kr' (활성)이 있는데 'c311158@mail.hongik.ac.kr'로 가입 시도)
                throw new IllegalArgumentException("이미 해당 학교에 동일한 이메일 아이디가 존재합니다.");
            }

            // 3c. [부활 계정 검사]
            // (여기까지 왔다면, existingUsers에는 '탈퇴' 상태의 계정만 존재함)
            
            // 사용자가 요청한 이메일('email')이 탈퇴한 계정의 이메일과 일치하는지 확인
            boolean canRevive = existingUsers.stream()
                    .anyMatch(u -> u.getEmail().equals(email));

            if (!canRevive) {
                // (e.g., 'c311158@g.hongik.ac.kr' (탈퇴)가 있는데 'c311158@mail.hongik.ac.kr'로 가입 시도)
                // -> 부활 유도 메시지 반환
                String existingEmail = existingUsers.get(0).getEmail(); // 첫 번째 탈퇴 계정 이메일
                throw new IllegalArgumentException(
                        "이미 '" + existingEmail + "' 이메일로 가입된 (탈퇴한) 계정이 있습니다. 해당 이메일로 가입하여 계정을 다시 활성화해주세요."
                );
            }
            // 'canRevive'가 true인 경우:
            // (e.g., 'c311158@g.hongik.ac.kr' (탈퇴)가 있는데, 정확히 'c311158@g.hongik.ac.kr'로 가입 시도)
            // -> 정상적인 '부활' 케이스이므로, 4번으로 넘어감
        }

        // 4. [기존] 모든 중복/부활 검사 통과 (신규 가입 또는 정상 부활)
        // -> 인증 메일 발송
        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + email, redisValue, DEFAULT_CODE_EXPIRATION_MIN);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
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
        // --- 1. 토큰 검증 및 정보 추출 (동일) ---
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰입니다.");
        }
        String email = jwtUtil.getEmailFromToken(token);
        Long campusId = jwtUtil.getCampusIdFromToken(token);
        if (campusId == null) {
            throw new IllegalArgumentException("유효하지 않은 회원가입 토큰입니다.");
        }

        // --- 2. 임시 프로필 정보 조회 (동일) ---
        String profileData = redisUtil.getData(REG_PROFILE_PREFIX + email);
        if (profileData == null) {
            throw new IllegalArgumentException("프로필 정보가 만료되었거나 유효하지 않습니다. 프로필 설정부터 다시 진행해주세요.");
        }
        String[] parts = profileData.split(":");
        String nickname = parts[0];
        String encodedPassword = parts[1];

        // --- 3. [신규] 조건부 유효성 검사 ---
        // (DTO에서 @NotNull을 제거했으므로, 서비스에서 직접 검사)
        validateAdditionalInfo(dto);

        // --- 4. 사용자 생성 또는 '부활' 처리 ---
        Optional<User> existingUserOpt = userRepository.findByEmail(email);
        boolean isReactivated;
        User savedUser;
        
        // [신규] userType에 따라 저장할 값을 null로 정제
        Integer entranceYear = (dto.userType() == UserType.UNDERGRAD || dto.userType() == UserType.GRAD) ? dto.entranceYear() : null;
        EnrollmentStatus status = (dto.userType() == UserType.UNDERGRAD || dto.userType() == UserType.GRAD) ? dto.enrollmentStatus() : null;
        Integer grade = (status == EnrollmentStatus.ENROLLED || status == EnrollmentStatus.LEAVE_OF_ABSENCE || status == EnrollmentStatus.MILITARY_LEAVE) ? dto.grade() : null;

        if (existingUserOpt.isPresent()) {
            // [부활 로직]
            User userToRevive = existingUserOpt.get();
            if (userToRevive.getAccountStatus() != AccountStatus.WITHDRAWN) {
                throw new IllegalArgumentException("이미 가입된 활성 계정입니다.");
            }
            // [수정] reRegister에도 정제된 값(null 포함)을 전달하도록 수정 필요
            // (지금은 reRegister 메서드가 AdditionalInfoRequestDto를 통째로 받으므로, 해당 메서드 내부에서 정제 로직이 필요함.
            //  우선은 기존 로직을 따르되, User.reRegister도 수정하는 것을 권장합니다.)
            userToRevive.reRegister(nickname, encodedPassword, dto.userType(), entranceYear, grade, status);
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
                    .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .userType(dto.userType())
                    .entranceYear(entranceYear) // 👈 [수정] 정제된 값(null 가능)
                    .grade(grade) // 👈 [수정] 정제된 값(null 가능)
                    .enrollmentStatus(status) // 👈 [수정] 정제된 값(null 가능)
                    .build();
            savedUser = userRepository.save(newUser);
            isReactivated = false;
        }

        // --- 5. 학과 정보 처리 (동일) ---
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

        // --- 6. 임시 데이터 삭제 및 토큰 발급 (동일) ---
        redisUtil.deleteData(REG_PROFILE_PREFIX + email);

        String accessToken = jwtUtil.createAccessToken(email);
        String refreshToken = jwtUtil.createRefreshToken(email);

        redisUtil.setData(REFRESH_TOKEN_PREFIX + email, refreshToken, 60 * 24 * 14);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(isReactivated)
                .build();
    }

    /**
     * [신규] 회원가입 3단계 DTO 조건부 유효성 검사 헬퍼 메서드
     */
    private void validateAdditionalInfo(AdditionalInfoRequestDto dto) {
        UserType userType = dto.userType();

        if (userType == UserType.UNDERGRAD || userType == UserType.GRAD) {
            // [규칙 2] 학생/대학원생은 입학년도, 재학상태 필수
            if (Objects.isNull(dto.entranceYear())) {
                throw new IllegalArgumentException("입학년도는 필수입니다.");
            }
            if (Objects.isNull(dto.enrollmentStatus())) {
                throw new IllegalArgumentException("재학 상태는 필수입니다.");
            }

            EnrollmentStatus status = dto.enrollmentStatus();
            if (status == EnrollmentStatus.ENROLLED || 
                status == EnrollmentStatus.LEAVE_OF_ABSENCE || 
                status == EnrollmentStatus.MILITARY_LEAVE) 
            {
                // [규칙 2-b] 재학/휴학/군휴학은 학년 필수
                if (Objects.isNull(dto.grade())) {
                    throw new IllegalArgumentException("학년은 필수입니다.");
                }
            } else if (status == EnrollmentStatus.GRADUATED || status == EnrollmentStatus.DROPPED_OUT) {
                // [규칙 2-a] 졸업/자퇴는 학년 불필요 (null이어야 함)
                if (Objects.nonNull(dto.grade())) {
                    throw new IllegalArgumentException("졸업 또는 자퇴 상태는 학년을 입력할 수 없습니다.");
                }
            }
        } else if (userType == UserType.PROFESSOR || userType == UserType.STAFF || userType == UserType.ETC) {
            // [규칙 1] 교수/교직원/기타는 학적 정보 불필요 (null이어야 함)
            if (Objects.nonNull(dto.entranceYear()) || Objects.nonNull(dto.grade()) || Objects.nonNull(dto.enrollmentStatus())) {
                throw new IllegalArgumentException("교수, 교직원 또는 기타 유형은 학적 정보를 입력할 수 없습니다.");
            }
        }
    }

    @Override
    @Transactional(readOnly = true) 
    public AuthResponseDto login(LoginRequestDto dto) {
        String email = dto.email().toLowerCase();
        
        // "이메일 또는 비밀번호가 일치하지 않습니다." 라는 공통 메시지 사용
        String errorMessage = "이메일 또는 비밀번호가 일치하지 않습니다.";

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(errorMessage));
        
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
             throw new IllegalArgumentException("탈퇴한 계정입니다."); // 탈퇴는 별도 안내
        }

        if (!passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new IllegalArgumentException(errorMessage);
        }

        // (로그인 성공)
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