// src/main/java/com/campusya/service/impl/AuthServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.domain.enums.BoardType;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.school.Campus;
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.auth.*;
import com.campusya.repository.board.BoardPinRepository;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.school.CampusRepository;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.school.SchoolEmailDomainRepository;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AuthService;
import com.campusya.util.JwtUtil;
import com.campusya.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.context.SecurityContextHolder; // 👈 [필수] 이 import가 추가되었습니다.
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.repository.character.CampusCharacterRepository; // 👈 [추가]
import com.campusya.domain.character.CampusCharacter;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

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
    private final BoardRepository boardRepository;
    private final BoardPinRepository boardPinRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final SpringTemplateEngine templateEngine;

    // --- Redis Key Prefixes --- //
    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String RESET_PW_CODE_PREFIX = "ResetPwCode_";
    private static final long DEFAULT_CODE_EXPIRATION_MIN = 3; // 3분
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    private static final String REFRESH_TOKEN_PREFIX = "RT_";
    
    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        String email = dto.email().toLowerCase();
        Long campusId = dto.campusId();

        String[] parts = email.split("@");
        if (parts.length != 2) {
            throw new IllegalArgumentException("유효하지 않은 이메일 형식입니다.");
        }
        String localPart = parts[0]; 
        String domain = parts[1];    

        if (!schoolEmailDomainRepository.existsByCampusIdAndDomain(campusId, domain)) {
            throw new IllegalArgumentException("선택한 캠퍼스에서 사용할 수 없는 이메일 도메인입니다.");
        }

        Campus currentCampus = campusRepository.findById(campusId)
                .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다. ID: " + campusId));
        Long schoolId = currentCampus.getSchool().getId();
        String emailPrefix = localPart + "@";

        List<User> existingUsers = userRepository.findAllBySchoolIdAndEmailPrefix(schoolId, emailPrefix + "%");

        if (!existingUsers.isEmpty()) {
            Optional<User> activeUser = existingUsers.stream()
                    .filter(u -> u.getAccountStatus() != AccountStatus.WITHDRAWN)
                    .findFirst();

            if (activeUser.isPresent()) {
                throw new IllegalArgumentException("이미 해당 학교에 동일한 이메일 아이디가 존재합니다.");
            }

            boolean canRevive = existingUsers.stream()
                    .anyMatch(u -> u.getEmail().equals(email));

            if (!canRevive) {
                String existingEmail = existingUsers.get(0).getEmail(); 
                throw new IllegalArgumentException(
                        "이미 '" + existingEmail + "' 이메일로 가입된 (탈퇴한) 계정이 있습니다. 해당 이메일로 가입하여 계정을 다시 활성화해주세요."
                );
            }
        }

        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + email, redisValue, DEFAULT_CODE_EXPIRATION_MIN);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            // 두 번째 인자 true는 멀티파트(이미지 등) 지원 여부, 세 번째는 인코딩
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            // Thymeleaf Context에 인증번호 주입
            Context context = new Context();
            context.setVariable("authCode", authCode); // HTML의 ${authCode} 부분

            // HTML 렌더링
            String htmlContent = templateEngine.process("auth-email", context);

            helper.setTo(email);
            helper.setSubject("[CampusYA] 회원가입 이메일 인증번호입니다.");
            helper.setText(htmlContent, true); // true = HTML 모드
            helper.setFrom("CampusYA Team <admin@campusya.kr>");

            mailSender.send(mimeMessage);
        } catch (Exception e) {
            // 로그를 남기고 예외를 다시 던지거나 처리
            throw new RuntimeException("이메일 발송 중 오류가 발생했습니다.", e);
        }
    }

    @Override
    public EmailVerifyResponseDto verifyEmail(EmailVerifyRequestDto dto) {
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
        String registrationToken = jwtUtil.createRegistrationToken(email, campusId);
        return new EmailVerifyResponseDto(registrationToken);
    }

    private String createAuthCode() {
        try {
            SecureRandom random = SecureRandom.getInstanceStrong();
            int num = random.nextInt(900000) + 100000;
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
        
        Character character = campusCharacterRepository.findFirstByCampusIdAndIsDefaultTrue(campusId)
                .map(CampusCharacter::getCharacter)
                .orElseGet(() -> campusCharacterRepository.findFirstByCampusId(campusId)
                        .map(CampusCharacter::getCharacter)
                        .orElseThrow(() -> new IllegalArgumentException("해당 캠퍼스의 캐릭터를 찾을 수 없습니다.")));
        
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

        validateAdditionalInfo(dto);

        Optional<User> existingUserOpt = userRepository.findByEmail(email);
        boolean isReactivated;
        User savedUser;
        
        Integer entranceYear = (dto.userType() == UserType.UNDERGRAD || dto.userType() == UserType.GRAD) ? dto.entranceYear() : null;
        EnrollmentStatus status = (dto.userType() == UserType.UNDERGRAD || dto.userType() == UserType.GRAD) ? dto.enrollmentStatus() : null;
        Integer grade = (status == EnrollmentStatus.ENROLLED || status == EnrollmentStatus.LEAVE_OF_ABSENCE || status == EnrollmentStatus.MILITARY_LEAVE) ? dto.grade() : null;

        if (existingUserOpt.isPresent()) {
            User userToRevive = existingUserOpt.get();
            if (userToRevive.getAccountStatus() != AccountStatus.WITHDRAWN) {
                throw new IllegalArgumentException("이미 가입된 활성 계정입니다.");
            }
            userToRevive.reRegister(nickname, encodedPassword, dto.userType(), entranceYear, grade, status);
            savedUser = userToRevive; 
            isReactivated = true;
        } else {
            Campus campus = campusRepository.findById(campusId)
                    .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다."));

            User newUser = User.builder()
                    .email(email) 
                    .nickname(nickname)
                    .password(encodedPassword)
                    .campus(campus)
                    .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .userType(dto.userType())
                    .entranceYear(entranceYear)
                    .grade(grade)
                    .enrollmentStatus(status)
                    .build();
            savedUser = userRepository.save(newUser);
            isReactivated = false;
        }

        // --- 학과 정보 처리 ---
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
            // (메모리 리스트 조작 코드 삭제됨 - DB 정합성 위해)
        });

        // Auto-Pin 실행 (DB에서 학과 정보 조회)
        autoPinBoards(savedUser);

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
     * 유저의 학과, 학년, 필수 게시판을 찾아 자동으로 핀을 생성합니다.
     */
    private void autoPinBoards(User user) {
        Long campusId = user.getCampus().getId();
        List<Board> boardsToPin = new ArrayList<>();

        // 1. 필수(ESSENTIAL) 게시판 조회
        boardsToPin.addAll(boardRepository.findAllByCampusIdAndType(campusId, BoardType.ESSENTIAL));

        // 2. 학과(MAJOR) 게시판 조회 - DB에서 직접 조회 (안전)
        List<UserDepartment> userDepartments = userDepartmentRepository.findAllByUser(user); 
        userDepartments.forEach(userDept -> {
            String deptName = userDept.getDepartment().getName(); 
            boardsToPin.addAll(boardRepository.findAllByCampusIdAndTypeAndTargetId(campusId, BoardType.MAJOR, deptName));
        });

        // 3. 학년(GRADE) 게시판 조회
        if (user.getGrade() != null) {
            // 1~3학년은 해당 숫자, 4학년 이상은 무조건 "4"로 매핑
            // (DB의 target_id 컬럼에 "1", "2", "3", "4" 라고 저장되어 있어야 함)
            String targetId = (user.getGrade() >= 4) ? "4" : String.valueOf(user.getGrade());
            
            // findBy... 를 사용하여 정확히 일치하는 1개만 가져옴
            boardRepository.findByCampusIdAndTypeAndTargetId(campusId, BoardType.GRADE, targetId)
                    .ifPresent(boardsToPin::add);
        }

        // 4. 핀 저장
        List<BoardPin> pins = boardsToPin.stream()
                .map(board -> BoardPin.builder()
                        .user(user)
                        .board(board)
                        .pinOrder(0)
                        .build())
                .toList();
        
        boardPinRepository.saveAll(pins);
    }
    
    private void validateAdditionalInfo(AdditionalInfoRequestDto dto) {
        UserType userType = dto.userType();

        if (userType == UserType.UNDERGRAD || userType == UserType.GRAD) {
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
                if (Objects.isNull(dto.grade())) {
                    throw new IllegalArgumentException("학년은 필수입니다.");
                }
            } else if (status == EnrollmentStatus.GRADUATED || status == EnrollmentStatus.DROPPED_OUT) {
                if (Objects.nonNull(dto.grade())) {
                    throw new IllegalArgumentException("졸업 또는 자퇴 상태는 학년을 입력할 수 없습니다.");
                }
            }
        } else if (userType == UserType.PROFESSOR || userType == UserType.STAFF || userType == UserType.ETC) {
            if (Objects.nonNull(dto.entranceYear()) || Objects.nonNull(dto.grade()) || Objects.nonNull(dto.enrollmentStatus())) {
                throw new IllegalArgumentException("교수, 교직원 또는 기타 유형은 학적 정보를 입력할 수 없습니다.");
            }
        }
    }

    @Override
    @Transactional(readOnly = true) 
    public AuthResponseDto login(LoginRequestDto dto) {
        String email = dto.email().toLowerCase();
        String errorMessage = "이메일 또는 비밀번호가 일치하지 않습니다.";

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(errorMessage));
        
        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
             throw new IllegalArgumentException("탈퇴한 계정입니다.");
        }

        if (!passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new IllegalArgumentException(errorMessage);
        }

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
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }

    @Override
    public AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto) {
        String refreshToken = dto.refreshToken();

        if (refreshToken == null || !jwtUtil.validateToken(refreshToken)) {
            throw new IllegalArgumentException("유효하지 않은 RefreshToken 입니다.");
        }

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
    
    @Override
    public void sendPasswordResetCode(PasswordResetCodeSendRequestDto dto) {
        String email = dto.email().toLowerCase();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("이미 탈퇴한 계정입니다.");
        }
        
        String authCode = createAuthCode();
        redisUtil.setData(RESET_PW_CODE_PREFIX + email, authCode, DEFAULT_CODE_EXPIRATION_MIN);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            // Thymeleaf Context 설정 (같은 템플릿 재사용)
            Context context = new Context();
            context.setVariable("authCode", authCode);
            
            // 템플릿 처리
            String htmlContent = templateEngine.process("auth-email", context);

            helper.setTo(email);
            helper.setSubject("[CampusYA] 비밀번호 재설정 인증번호입니다.");
            helper.setText(htmlContent, true); // HTML 모드
            helper.setFrom("CampusYA Team <admin@campusya.kr>");

            mailSender.send(mimeMessage);
        } catch (Exception e) {
            throw new RuntimeException("이메일 발송 중 오류가 발생했습니다.", e);
        }
    }

    @Override
    public PasswordResetTokenResponseDto verifyPasswordResetCode(PasswordResetCodeVerifyRequestDto dto) {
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

        String resetToken = jwtUtil.createPasswordResetToken(email);
        
        return new PasswordResetTokenResponseDto(resetToken);
    }

    @Override
    public void resetPassword(String bearerToken, PasswordResetRequestDto dto) {
        String token = jwtUtil.resolveToken(bearerToken);
        if (token == null || !jwtUtil.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 토큰이거나 만료되었습니다.");
        }
        
        String email = jwtUtil.getEmailFromToken(token);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        if (user.getAccountStatus() == AccountStatus.WITHDRAWN) {
            throw new IllegalArgumentException("탈퇴한 계정은 비밀번호를 변경할 수 없습니다.");
        }

        String newEncodedPassword = passwordEncoder.encode(dto.newPassword());
        user.updatePassword(newEncodedPassword);
        
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email);
    }
}