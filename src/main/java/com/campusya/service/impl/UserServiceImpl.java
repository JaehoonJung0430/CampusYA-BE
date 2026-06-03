package com.campusya.service.impl;

import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.PetitionSortType;
import com.campusya.domain.enums.TermCategory;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.user.PasswordUpdateRequestDto;
import com.campusya.dto.user.UserDepartmentResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.dto.character.CharacterUpdateRequestDto;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.board.post.PostScrapRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.repository.notice.NoticeScrapRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.petition.SignatureRepository;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.S3UploadService;
import com.campusya.service.UserService;
import com.campusya.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.campusya.domain.term.Term;
import com.campusya.domain.term.UserTermAgreement;
import com.campusya.dto.term.TermConsentToggleResponseDto;
import com.campusya.repository.term.TermRepository;
import com.campusya.repository.term.UserTermAgreementRepository;
import lombok.extern.slf4j.Slf4j;
import java.util.Optional;
import com.campusya.dto.term.TermConsentResponseDto;
import java.util.List;
import java.util.stream.Collectors;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostLike;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.HashSet;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final RedisUtil redisUtil;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final S3UploadService s3UploadService;
    private final PasswordEncoder passwordEncoder;
    private final NoticeScrapRepository noticeScrapRepository;
    private final PostScrapRepository postScrapRepository;
    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final TermRepository termRepository;
    private final UserTermAgreementRepository userTermAgreementRepository;
    private final Random random = new Random();

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public UserResponseDto getMyInfo() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // 1. 캐릭터 결정 로직
        Character character = null;

        if (user.getCurrentCharacterId() != null) {
            character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        }

        if (character == null) {
            List<CampusCharacter> characters = campusCharacterRepository.findAllByCampusId(campusId);
            character = characters.stream()
                    .filter(CampusCharacter::getIsDefault)
                    .map(CampusCharacter::getCharacter)
                    .findFirst()
                    .orElseGet(() -> characters.isEmpty() ? null : characters.get(0).getCharacter());
        }

        // 2. 이미지 및 이름 설정
        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) {
            characterName = character.getName();
            
            // HOME 이미지는 랜덤
            List<CharacterImage> homeImages = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!homeImages.isEmpty()) {
                homeImageUrl = homeImages.get(random.nextInt(homeImages.size())).getImageUrl();
            } else {
                homeImageUrl = character.getSelectionImageUrl();
            }

            // AI 이미지는 대표 이미지로 고정
            aiImageUrl = character.getSelectionImageUrl();
        }

        // 프라이빗 학생증 내부 Key를 3분짜리 임시 보안 URL로 변환
        String studentIdPresignedUrl = null;
        if (user.getStudentIdImageUrl() != null) {
            studentIdPresignedUrl = s3UploadService.generatePresignedUrl(user.getStudentIdImageUrl());
        }

        return UserResponseDto.builder()
                .nickname(user.getNickname())
                .email(user.getEmail())
                .profileImageUrl(user.getProfileImageUrl())
                .schoolName(user.getCampus().getSchool().getName())
                .campusName(user.getCampus().getName())
                .campusShortName(user.getCampus().getShortName())
                .homeCharacterImageUrl(homeImageUrl)
                .aiCharacterImageUrl(aiImageUrl)
                .aiCharacterName(characterName)
                .role(user.getRole())
                .userType(user.getUserType())
                .entranceYear(user.getEntranceYear())
                .enrollmentStatus(user.getEnrollmentStatus())
                .grade(user.getGrade())
                .departments(user.getDepartments().stream().map(UserDepartmentResponseDto::from).collect(Collectors.toList()))
                .studentIdImageUrl(studentIdPresignedUrl)
                .build();
    }

    @Transactional
    @Override
    public void updateMyInfo(UserUpdateRequestDto dto) {
        User user = getCurrentUser();

        // 1. 닉네임 중복 체크
        if (dto.nickname() != null && !user.getNickname().equals(dto.nickname())) {
            if (userRepository.existsByNickname(dto.nickname())) {
                throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
            }
        }

        // 2. 변경할 값(Next Value) 임시 계산
        // (요청 값이 없으면 기존 값을 가져옴 -> 여기서 기존 학생 데이터가 딸려오는 것이 문제)
        String nextNickname = (dto.nickname() != null) ? dto.nickname() : user.getNickname();
        UserType nextUserType = (dto.userType() != null) ? dto.userType() : user.getUserType();
        
        Integer tempEntranceYear = (dto.entranceYear() != null) ? dto.entranceYear() : user.getEntranceYear();
        Integer tempGrade = (dto.grade() != null) ? dto.grade() : user.getGrade();
        EnrollmentStatus tempStatus = (dto.enrollmentStatus() != null) ? dto.enrollmentStatus() : user.getEnrollmentStatus();

        // 3. [핵심 수정] 사용자 타입에 따라 데이터 정제 (Sanitization)
        // 유효성 검사 *이전*에, 교수/직원이라면 학적 정보를 강제로 NULL로 만듭니다.
        boolean isStudent = (nextUserType == UserType.UNDERGRAD || nextUserType == UserType.GRAD);
        
        Integer finalEntranceYear = isStudent ? tempEntranceYear : null;
        EnrollmentStatus finalStatus = isStudent ? tempStatus : null;
        
        // 학년은 '재학/휴학' 상태일 때만 유효함
        boolean hasGrade = (finalStatus == EnrollmentStatus.ENROLLED || 
                            finalStatus == EnrollmentStatus.LEAVE_OF_ABSENCE || 
                            finalStatus == EnrollmentStatus.MILITARY_LEAVE);
        Integer finalGrade = (isStudent && hasGrade) ? tempGrade : null;

        // 4. [순서 변경] 정제된 데이터(final 변수)로 유효성 검증 수행
        // 이제 교수는 학적 정보가 null이므로 검증을 통과합니다.
        validateUpdateInfo(nextUserType, finalEntranceYear, finalGrade, finalStatus);

        // 5. 업데이트 수행
        user.update(nextNickname, nextUserType, finalEntranceYear, finalGrade, finalStatus);

        // 6. 학과 정보 업데이트 (교수도 학과 정보 저장 가능!)
        if (dto.departments() != null) {
            userDepartmentRepository.deleteAllByUser(user);
            dto.departments().forEach(deptInfo -> {
                Department department = departmentRepository.findById(deptInfo.departmentId())
                        .orElseThrow(() -> new IllegalArgumentException("학과 정보를 찾을 수 없습니다."));
                UserDepartment userDepartment = UserDepartment.builder()
                        .user(user)
                        .department(department)
                        .id(new UserDepartmentId(user.getId(), department.getId(), deptInfo.majorType()))
                        .build();
                userDepartmentRepository.save(userDepartment);
            });
        }
    }

    private void validateUpdateInfo(UserType userType, Integer entranceYear, Integer grade, EnrollmentStatus status) {
        if (userType == UserType.UNDERGRAD || userType == UserType.GRAD) {
            if (Objects.isNull(entranceYear)) {
                throw new IllegalArgumentException("입학년도는 필수입니다.");
            }
            if (Objects.isNull(status)) {
                throw new IllegalArgumentException("재학 상태는 필수입니다.");
            }
            
            if (status == EnrollmentStatus.ENROLLED || 
                status == EnrollmentStatus.LEAVE_OF_ABSENCE || 
                status == EnrollmentStatus.MILITARY_LEAVE) 
            {
                if (Objects.isNull(grade)) {
                    throw new IllegalArgumentException("학년은 필수입니다.");
                }
            } else if (status == EnrollmentStatus.GRADUATED || status == EnrollmentStatus.DROPPED_OUT) {
                if (Objects.nonNull(grade)) {
                    throw new IllegalArgumentException("졸업 또는 자퇴 상태는 학년을 입력할 수 없습니다.");
                }
            }
        } else if (userType == UserType.PROFESSOR || userType == UserType.STAFF || userType == UserType.ETC) {
            if (Objects.nonNull(entranceYear) || Objects.nonNull(grade) || Objects.nonNull(status)) {
                throw new IllegalArgumentException("교수, 교직원 또는 기타 유형은 학적 정보를 입력할 수 없습니다.");
            }
        }
    }

    @Transactional
    @Override
    public void deleteMyAccount() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        user.withdraw();
        redisUtil.deleteData("RT_" + email);
    }

    @Override
    public Page<PostListResponseDto> getMyPosts(Pageable pageable) {
        User user = getCurrentUser();
        Page<Post> posts = postRepository.findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(user, pageable);
        
        return convertToDtoWithStatus(posts, user);
    }

    @Override
    public Page<CommentResponseDto> getMyComments(Pageable pageable) {
        User user = getCurrentUser();
        return commentRepository.findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(user, pageable)
                .map(CommentResponseDto::from);
    }

    @Override
    public Page<PostListResponseDto> getMyLikedPosts(Pageable pageable) {
        User user = getCurrentUser();
        Page<Post> posts = postLikeRepository.findLikedPostsByUser(user, pageable)
                .map(PostLike::getPost);
        
        return convertToDtoWithStatus(posts, user);
    }

    @Override
    public Page<CommentResponseDto> getMyLikedComments(Pageable pageable) {
        User user = getCurrentUser();
        return commentLikeRepository.findLikedCommentsByUser(user, pageable)
                .map(commentLike -> CommentResponseDto.from(commentLike.getComment()));
    }
    
    @Override
    public Page<PostListResponseDto> getMyScrappedPosts(Pageable pageable) {
        User user = getCurrentUser();
        Page<Post> posts = postScrapRepository.findScrappedPostsByUser(user, pageable);
        
        return convertToDtoWithStatus(posts, user);
    }

    private Page<PostListResponseDto> convertToDtoWithStatus(Page<Post> posts, User user) {
        Set<Long> likedPostIds = new HashSet<>(postLikeRepository.findLikedPostIdsByUser(user));
        Set<Long> scrappedPostIds = new HashSet<>(postScrapRepository.findScrappedPostIdsByUser(user));

        return posts.map(post -> {
            boolean isLiked = likedPostIds.contains(post.getId());
            boolean isScrapped = scrappedPostIds.contains(post.getId());
            return PostListResponseDto.from(post, isLiked, isScrapped);
        });
    }

    @Transactional
    @Override
    public void updateProfileImage(MultipartFile imageFile) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("이미지 파일이 비어있습니다.");
        }
        User user = getCurrentUser();
        String oldImageUrl = user.getProfileImageUrl();
        String newImageUrl = s3UploadService.uploadFile(imageFile, "profile");
        user.updateProfileImage(newImageUrl);
        if (oldImageUrl != null && !oldImageUrl.equals(User.DEFAULT_PROFILE_IMAGE_URL)) {
            s3UploadService.deleteFile(oldImageUrl);
        }
    }

    // 학생증 이미지 갱신 로직 (과거 증빙 보존을 위해 기존 파일 삭제 X)
    @Transactional
    @Override
    public void updateStudentIdImage(MultipartFile imageFile) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("이미지 파일이 비어있습니다.");
        }
        User user = getCurrentUser();

        // 1. 프라이빗 버킷에 새 파일 업로드 (퍼블릭 URL이 아닌 '내부 Key' 반환)
        String newImageKey = s3UploadService.uploadPrivateFile(imageFile, "student-id");

        // 2. User 엔티티의 최신 학생증 필드만 갱신 (기존 S3 파일 유지)
        user.updateStudentIdImage(newImageKey);
    }

    @Transactional
    @Override
    public void updatePassword(PasswordUpdateRequestDto dto) {
        User user = getCurrentUser();
        if (!passwordEncoder.matches(dto.currentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("현재 비밀번호가 일치하지 않습니다.");
        }
        user.updatePassword(passwordEncoder.encode(dto.newPassword()));
    }

    @Override
    public Page<NoticeListResponseDto> getMyScrappedNotices(Pageable pageable) {
        User user = getCurrentUser();
        return noticeScrapRepository.findScrappedNoticesByUser(user, pageable)
                .map(NoticeListResponseDto::from);
    }

    @Override
    public Page<PetitionResponseDto> getMyPetitions(Pageable pageable) {
        User user = getCurrentUser();
        return petitionRepository.findAllByUser(user, pageable)
                .map(PetitionResponseDto::fromForList);
    }

    @Override
    public Page<PetitionResponseDto> getMySignedPetitions(Pageable pageable, PetitionSortType sortType) {
        User user = getCurrentUser();
        return signatureRepository.findPetitionsSignedByUser(user, pageable)
                .map(PetitionResponseDto::fromForList);
    }

    @Override
    @Transactional
    public void updateMyCharacter(CharacterUpdateRequestDto dto) {
        User user = getCurrentUser();
        Character character = characterRepository.findById(dto.characterId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 캐릭터입니다."));
        
        user.updateCurrentCharacter(character.getId());
    }

    @Override
    public TermConsentToggleResponseDto toggleTermConsent(String email, Long termId, String ipAddress, String userAgent) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Term term = termRepository.findById(termId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 약관입니다."));

        // 🚨 [안전장치] 필수 약관은 마이페이지에서 철회 불가!
        if (term.getIsRequired()) {
            throw new IllegalArgumentException("필수 약관은 동의를 철회할 수 없습니다.");
        }

        // 기존 동의 이력 조회
        Optional<UserTermAgreement> agreementOpt = userTermAgreementRepository.findByUserAndTerm(user, term);

        boolean isAgreedNow;

        if (agreementOpt.isPresent()) {
            // [철회 로직] 이미 동의 내역이 존재함 -> 토글 Off (데이터 삭제)
            userTermAgreementRepository.delete(agreementOpt.get());
            isAgreedNow = false;
            log.info("User(ID:{}) 선택 약관(ID:{}) 동의 철회 완료", user.getId(), termId);
        } else {
            // [재동의 로직] 동의 내역이 없음 -> 토글 On (데이터 생성)
            UserTermAgreement newAgreement = UserTermAgreement.builder()
                    .user(user)
                    .term(term)
                    .ipAddress(ipAddress)
                    .userAgent(userAgent)
                    .build();
            userTermAgreementRepository.save(newAgreement);
            isAgreedNow = true;
            log.info("User(ID:{}) 선택 약관(ID:{}) 재동의 완료", user.getId(), termId);
        }

        return TermConsentToggleResponseDto.builder()
                .termId(termId)
                .isAgreed(isAgreedNow)
                .build();
    }

    // 내 약관 동의 상태 목록 조회 로직
    @Transactional(readOnly = true)
    @Override
    public List<TermConsentResponseDto> getMyTermConsents(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 1. 활성화된 전체 약관 조회 (노출 순서대로)
        List<Term> activeTerms = termRepository.findAllByIsActiveTrueAndCategoryOrderByDisplayOrderAsc(TermCategory.SIGN_UP);

        // 2. 유저의 현재 동의 이력 모두 조회
        List<UserTermAgreement> userAgreements = userTermAgreementRepository.findAllByUser(user);

        // 3. 약관별 상태 매핑
        return activeTerms.stream().map(term -> {
            boolean isAgreed = userAgreements.stream()
                    .filter(agreement -> agreement.getTerm().getId().equals(term.getId()))
                    .findFirst()
                    .map(UserTermAgreement::getIsAgreed)
                    .orElse(false); // 이력이 전혀 없으면 미동의(false) 상태로 간주

            return TermConsentResponseDto.builder()
                    .termId(term.getId())
                    .title(term.getTitle())
                    .isRequired(term.getIsRequired())
                    .isAgreed(isAgreed)
                    .build();
        }).collect(Collectors.toList());
    }
}