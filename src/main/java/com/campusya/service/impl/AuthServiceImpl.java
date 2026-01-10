package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.*;
import com.campusya.domain.school.Campus;
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.auth.*;
import com.campusya.repository.board.BoardPinRepository;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.character.CampusCharacterRepository;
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
import com.resend.Resend; // 👈 Resend 클라이언트
import com.resend.services.emails.model.SendEmailRequest; // 👈 [v2.0.0] 요청 객체
import com.resend.services.emails.model.SendEmailResponse; // 👈 [v2.0.0] 응답 객체
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Slf4j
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
    
    // private final JavaMailSender mailSender; // ❌ [삭제] SMTP 제거됨
    
    private final RedisUtil redisUtil;
    private final JwtUtil jwtUtil;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final BoardRepository boardRepository;
    private final BoardPinRepository boardPinRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final SpringTemplateEngine templateEngine;

    // 👇 [추가] application.yml에서 Resend API Key 주입
    @Value("${resend.api.key}")
    private String resendApiKey;

    // --- Redis Key Prefixes --- //
    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String RESET_PW_CODE_PREFIX = "ResetPwCode_";
    private static final long DEFAULT_CODE_EXPIRATION_MIN = 3; 
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    private static final String REFRESH_TOKEN_PREFIX = "RT_";

    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        String email = dto.email().toLowerCase();
        Long campusId = dto.campusId();

        // [기존 로직 유지] 이메일 형식 및 도메인 검증
        String[] parts = email.split("@");
        if (parts.length != 2) throw new IllegalArgumentException("유효하지 않은 이메일 형식입니다.");
        String localPart = parts[0];
        String domain = parts[1];

        if (!schoolEmailDomainRepository.existsByCampusIdAndDomain(campusId, domain)) {
            throw new IllegalArgumentException("선택한 캠퍼스에서 사용할 수 없는 이메일 도메인입니다.");
        }

        Campus currentCampus = campusRepository.findById(campusId)
                .orElseThrow(() -> new IllegalArgumentException("캠퍼스 정보를 찾을 수 없습니다. ID: " + campusId));
        Long schoolId = currentCampus.getSchool().getId();
        String emailPrefix = localPart + "@";

        // [기존 로직 유지] 중복 가입 체크
        List<User> existingUsers = userRepository.findAllBySchoolIdAndEmailPrefix(schoolId, emailPrefix + "%");
        if (!existingUsers.isEmpty()) {
            Optional<User> activeUser = existingUsers.stream()
                    .filter(u -> u.getAccountStatus() != AccountStatus.WITHDRAWN)
                    .findFirst();
            if (activeUser.isPresent()) {
                throw new IllegalArgumentException("이미 해당 학교에 동일한 이메일 아이디가 존재합니다.");
            }
            boolean canRevive = existingUsers.stream().anyMatch(u -> u.getEmail().equals(email));
            if (!canRevive) {
                throw new IllegalArgumentException("이미 '" + existingUsers.get(0).getEmail() + "' 이메일로 가입된 (탈퇴한) 계정이 있습니다.");
            }
        }

        // [기존 로직 유지] 인증번호 생성 및 Redis 저장
        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + email, redisValue, DEFAULT_CODE_EXPIRATION_MIN);

        // ✅ [수정됨] Resend API 사용 (v2.0.0)
        try {
            // Thymeleaf 템플릿 처리 (기존과 동일)
            Context context = new Context();
            context.setVariable("authCode", authCode);
            String htmlContent = templateEngine.process("auth-email", context);

            Resend resend = new Resend(resendApiKey);

            SendEmailRequest request = SendEmailRequest.builder()
                    // 👇 요청하신 이름 형식 적용
                    .from("CampusYA Team <admin@campusya.kr>") 
                    .to(email)
                    .subject("[CampusYA] 회원가입 이메일 인증번호입니다.")
                    .html(htmlContent)
                    .build();

            SendEmailResponse data = resend.emails().send(request);
            log.info("Resend 이메일 발송 성공. ID: {}", data.getId());

        } catch (Exception e) {
            log.error("Resend 이메일 발송 실패", e);
            throw new RuntimeException("이메일 발송 중 오류가 발생했습니다: " + e.getMessage());
        }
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

        // ✅ [수정됨] Resend API 사용
        try {
            Context context = new Context();
            context.setVariable("authCode", authCode);
            String htmlContent = templateEngine.process("auth-email", context);

            Resend resend = new Resend(resendApiKey);

            SendEmailRequest request = SendEmailRequest.builder()
                    .from("CampusYA Team <admin@campusya.kr>")
                    .to(email)
                    .subject("[CampusYA] 비밀번호 재설정 인증번호입니다.")
                    .html(htmlContent)
                    .build();

            SendEmailResponse data = resend.emails().send(request);
            log.info("Resend 비밀번호 재설정 메일 발송 성공. ID: {}", data.getId());

        } catch (Exception e) {
            log.error("Resend 이메일 발송 실패", e);
            throw new RuntimeException("이메일 발송 중 오류가 발생했습니다.", e);
        }
    }

    // --- 아래 코드는 기존과 100% 동일 (변경 없음) ---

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

            // ✅ [확인 완료] 기본 캐릭터 설정 로직 유지됨
            Character defaultCharacter = campusCharacterRepository.findFirstByCampusIdAndIsDefaultTrue(campusId)
                .map(CampusCharacter::getCharacter)
                .orElseGet(() -> campusCharacterRepository.findFirstByCampusId(campusId)
                        .map(CampusCharacter::getCharacter)
                        .orElseThrow(() -> new IllegalArgumentException("해당 캠퍼스의 캐릭터를 찾을 수 없습니다.")));

            User newUser = User.builder()
                    .email(email) 
                    .nickname(nickname)
                    .password(encodedPassword)
                    .campus(campus)
                    .profileImageUrl(User.DEFAULT_PROFILE_IMAGE_URL)
                    .currentCharacter(defaultCharacter) // 👈 캐릭터 지정 OK
                    .userType(dto.userType())
                    .entranceYear(entranceYear)
                    .grade(grade)
                    .enrollmentStatus(status)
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

    private void autoPinBoards(User user) {
        Long campusId = user.getCampus().getId();
        List<Board> boardsToPin = new ArrayList<>();

        boardsToPin.addAll(boardRepository.findAllByCampusIdAndType(campusId, BoardType.ESSENTIAL));

        List<UserDepartment> userDepartments = userDepartmentRepository.findAllByUser(user); 
        userDepartments.forEach(userDept -> {
            String deptName = userDept.getDepartment().getName(); 
            boardsToPin.addAll(boardRepository.findAllByCampusIdAndTypeAndTargetId(campusId, BoardType.MAJOR, deptName));
        });

        if (user.getGrade() != null) {
            String targetId = (user.getGrade() >= 4) ? "4" : String.valueOf(user.getGrade());
            boardRepository.findByCampusIdAndTypeAndTargetId(campusId, BoardType.GRADE, targetId)
                    .ifPresent(boardsToPin::add);
        }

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