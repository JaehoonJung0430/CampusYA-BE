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
import com.campusya.domain.academics.Semester;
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
import com.campusya.repository.academics.SemesterRepository;
import com.campusya.service.AuthService;
import com.campusya.util.JwtUtil;
import com.campusya.util.RedisUtil;
import com.resend.Resend; 
import com.resend.services.emails.model.SendEmailRequest;
import com.resend.services.emails.model.SendEmailResponse; 
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import com.campusya.domain.term.Term;
import com.campusya.domain.term.UserTermAgreement;
import com.campusya.repository.term.TermRepository;
import com.campusya.repository.term.UserTermAgreementRepository;
import java.util.HashSet;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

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
        private final TermRepository termRepository;
    private final UserTermAgreementRepository userTermAgreementRepository;

    private final PasswordEncoder passwordEncoder;
    
    private final RedisUtil redisUtil;
    private final JwtUtil jwtUtil;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final BoardRepository boardRepository;
    private final BoardPinRepository boardPinRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final SemesterRepository semesterRepository; 
    private final SpringTemplateEngine templateEngine;

    @Value("${resend.api.key}")
    private String resendApiKey;

    // --- Redis Key Prefixes --- //
    private static final String AUTH_CODE_PREFIX = "AuthCode_";
    private static final String RESET_PW_CODE_PREFIX = "ResetPwCode_";
    private static final long DEFAULT_CODE_EXPIRATION_MIN = 3; 
    private static final String REG_PROFILE_PREFIX = "RegProfile_";
    
    // [변경] 토큰 자체를 키로 쓰기 위해 Prefix 변경 (구분이 쉽도록)
    private static final String REFRESH_TOKEN_PREFIX = "RT:"; 
    // [설정] 리프레시 토큰 유효기간 (JwtUtil과 동일하게 6개월로 설정)
    private static final long REFRESH_TOKEN_DURATION_MIN = 60 * 24 * 7 * 4 * 6; // 약 6개월

    @Override
    public void sendVerificationEmail(EmailSendRequestDto dto) {
        String email = dto.email().toLowerCase();
        Long campusId = dto.campusId();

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

        String authCode = createAuthCode();
        String redisValue = authCode + ":" + dto.campusId();
        redisUtil.setData(AUTH_CODE_PREFIX + email, redisValue, DEFAULT_CODE_EXPIRATION_MIN);

        try {
            Context context = new Context();
            context.setVariable("authCode", authCode);
            String htmlContent = templateEngine.process("auth-email", context);

            Resend resend = new Resend(resendApiKey);

            SendEmailRequest request = SendEmailRequest.builder()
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
    // 파라미터에 String ipAddress, String userAgent 가 정확히 들어갔는지 확인하세요!
    public AuthResponseDto completeRegistration(String bearerToken, AdditionalInfoRequestDto dto, String ipAddress, String userAgent) { 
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

        // 약관 동의 내역 검증 로직 호출 (필수 약관이 모두 포함되어 있는지)
        validateTermAgreements(dto.agreedTermIds());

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
                    .currentCharacterId(defaultCharacter.getId()) 
                    
                    .userType(dto.userType())
                    .entranceYear(entranceYear)
                    .grade(grade)
                    .enrollmentStatus(status)
                    .build();
            savedUser = userRepository.save(newUser);
            isReactivated = false;
        }

        // 유저 엔티티 저장 후, 동의한 약관 이력(UserTermAgreement) Bulk Insert
        saveTermAgreements(savedUser, dto.agreedTermIds(), ipAddress, userAgent);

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

        // -----------------------------------------------------------
        // 학기 데이터 초기화 (신규 가입이거나, 학기 데이터가 없는 경우)
        // -----------------------------------------------------------
        if (!semesterRepository.existsByUser(savedUser)) {
            createInitialSemesters(savedUser);
        }

        redisUtil.deleteData(REG_PROFILE_PREFIX + email);

        String accessToken = jwtUtil.createAccessToken(email);
        String refreshToken = jwtUtil.createRefreshToken(email);

        redisUtil.setData(REFRESH_TOKEN_PREFIX + refreshToken, email, REFRESH_TOKEN_DURATION_MIN);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(isReactivated)
                .build();
    }

    /**
     * 회원가입/재가입 시 기본 게시판 자동 핀 (중복 방지 로직 추가)
     */
    private void autoPinBoards(User user) {
        Long campusId = user.getCampus().getId();
        
        // 1. 핀 할 대상 게시판 목록 수집 (기존 로직 동일)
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

        // ---------------------------------------------------------
        // [FIX] 중복 핀 방지 로직 추가
        // 재가입 유저의 경우, 탈퇴 전의 BoardPin 데이터가 남아있을 수 있음.
        // 따라서 이미 핀 된 게시판은 제외하고 '새로운' 것만 저장해야 함.
        // ---------------------------------------------------------
        
        // 2. 현재 유저가 이미 가지고 있는 핀(Board ID) 조회
        Set<Long> existingBoardIds = boardPinRepository.findAllByUserOrderByPinOrderAsc(user).stream()
                .map(pin -> pin.getBoard().getId())
                .collect(Collectors.toSet());

        // 3. 이미 존재하는 핀은 제외하고, 새로운 핀 객체 생성
        List<BoardPin> newPins = boardsToPin.stream()
                .filter(board -> !existingBoardIds.contains(board.getId())) // 중복 제거 필터링
                .map(board -> BoardPin.builder()
                        .user(user)
                        .board(board)
                        .pinOrder(0)
                        .build())
                .toList();
        
        // 4. 새로운 핀이 있을 경우에만 저장
        if (!newPins.isEmpty()) {
            boardPinRepository.saveAll(newPins);
            log.info("User(ID:{}) 재가입/가입으로 인한 게시판 핀 {}개 추가 완료", user.getId(), newPins.size());
        } else {
            log.info("User(ID:{}) 재가입 - 기존 핀 정보가 유지되어 추가할 핀이 없습니다.", user.getId());
        }
    }

    // 1-1 ~ 6-2 + ETC 학기 생성
    private void createInitialSemesters(User user) {
        List<Semester> semesters = new ArrayList<>();
        
        // 1~6학년, 1,2학기
        for (int grade = 1; grade <= 6; grade++) {
            semesters.add(Semester.builder().user(user).grade(grade).term("1").isOutside(false).build());
            semesters.add(Semester.builder().user(user).grade(grade).term("2").isOutside(false).build());
        }
        // 기타 학기 (grade=0, term="ETC")
        semesters.add(Semester.builder().user(user).grade(0).term("ETC").isOutside(false).build());

        semesterRepository.saveAll(semesters);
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

        // [변경] Key: RT:{토큰값}, Value: {이메일} -> 멀티 디바이스 지원 (기존 토큰을 덮어쓰지 않음)
        redisUtil.setData(REFRESH_TOKEN_PREFIX + refreshToken, user.getEmail(), REFRESH_TOKEN_DURATION_MIN);

        return AuthResponseDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .isReactivated(false) 
                .build();
    }

    @Override
    public void logout() {
        // [Note] 멀티 디바이스 환경에서는 RefreshToken 없이는 특정 기기만 로그아웃 시키기 어렵습니다.
        // 현재는 클라이언트에서 Access/Refresh Token을 삭제하는 것으로 로그아웃을 처리하며,
        // 서버의 Redis 데이터는 만료 시간(6개월) 후 자동으로 삭제됩니다.
        
        // 기존 코드: redisUtil.deleteData(REFRESH_TOKEN_PREFIX + email); 
        // -> 이 코드는 더 이상 작동하지 않으므로(키 구조 변경) 제거하거나 주석 처리합니다.
    }

    @Override
    public AuthResponseDto refreshAccessToken(TokenRefreshRequestDto dto) {
        String refreshToken = dto.refreshToken();

        if (refreshToken == null || !jwtUtil.validateToken(refreshToken)) {
            throw new IllegalArgumentException("유효하지 않은 RefreshToken 입니다.");
        }

        // [변경] Redis에서 토큰값(Key)으로 이메일(Value)을 찾습니다.
        String email = redisUtil.getData(REFRESH_TOKEN_PREFIX + refreshToken);
        
        // null이면 이미 사용되었거나 만료된 토큰
        if (email == null) {
            throw new IllegalArgumentException("로그아웃되었거나 유효하지 않은 RefreshToken 입니다.");
        }

        // Token Rotation: 기존 토큰 삭제 (재사용 방지)
        redisUtil.deleteData(REFRESH_TOKEN_PREFIX + refreshToken);

        String newAccessToken = jwtUtil.createAccessToken(email);
        String newRefreshToken = jwtUtil.createRefreshToken(email);

        // 새 토큰 저장
        redisUtil.setData(REFRESH_TOKEN_PREFIX + newRefreshToken, email, REFRESH_TOKEN_DURATION_MIN);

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
        
        // [Note] 키 구조 변경으로 인해, 여기서 모든 기기를 강제 로그아웃 시키려면 
        // Redis의 모든 키를 스캔해야 하는데 이는 성능 이슈가 있습니다.
        // 현재는 비밀번호 변경 후에도 기존 로그인된 기기들은 유지됩니다.
    }

    // --- 약관 검증 및 저장 프라이빗 메서드 --- //
    
    /**
     * 필수 약관 포함 여부 및 유효하지 않은 약관 ID 요청을 엄격하게 검증합니다.
     */
    private void validateTermAgreements(List<Long> agreedTermIds) {
        if (agreedTermIds == null || agreedTermIds.isEmpty()) {
            throw new IllegalArgumentException("약관 동의 내역이 없습니다.");
        }

        // 1. DB에 존재하는 '활성화된 전체 약관' 조회
        List<Term> allActiveTerms = termRepository.findAllByIsActiveTrueOrderByDisplayOrderAsc();
        Set<Long> validTermIds = allActiveTerms.stream().map(Term::getId).collect(Collectors.toSet());

        // 2. [신규 추가] 존재하지 않거나 비활성화된 약관 ID가 요청에 포함되어 있는지 검증 (9999 방어)
        for (Long requestedId : agreedTermIds) {
            if (!validTermIds.contains(requestedId)) {
                throw new IllegalArgumentException("유효하지 않거나 비활성화된 약관 ID가 포함되어 있습니다: " + requestedId);
            }
        }

        // 3. 필수 약관 누락 검증
        Set<Long> agreedIdsSet = new HashSet<>(agreedTermIds);
        for (Term term : allActiveTerms) {
            if (term.getIsRequired() && !agreedIdsSet.contains(term.getId())) {
                throw new IllegalArgumentException("필수 약관에 동의해야 합니다: " + term.getTitle());
            }
        }
    }

    /**
     * 사용자가 동의한 약관 이력을 DB에 저장합니다.
     */
    private void saveTermAgreements(User user, List<Long> agreedTermIds, String ipAddress, String userAgent) {
        List<Term> terms = termRepository.findAllById(agreedTermIds);
        
        List<UserTermAgreement> agreements = terms.stream()
                .map(term -> UserTermAgreement.builder()
                        .user(user)
                        .term(term)
                        .ipAddress(ipAddress)
                        .userAgent(userAgent)
                        .build())
                .toList();
                
        userTermAgreementRepository.saveAll(agreements);
        log.info("User(ID:{}) 약관 동의 이력 {}건 저장 완료", user.getId(), agreements.size());
    }
}