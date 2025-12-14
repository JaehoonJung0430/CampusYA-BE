package com.campusya.service.impl;

import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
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

import com.campusya.domain.board.post.Post; // Post Import
import com.campusya.domain.board.post.PostLike; // 👈 [추가] PostLike Import

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.HashSet;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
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
            
            // [수정] HOME 이미지는 랜덤
            List<CharacterImage> homeImages = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!homeImages.isEmpty()) {
                homeImageUrl = homeImages.get(random.nextInt(homeImages.size())).getImageUrl();
            } else {
                homeImageUrl = character.getSelectionImageUrl();
            }

            // [수정] AI 이미지는 대표 이미지로 고정 (CharacterImageType.AI 삭제됨)
            aiImageUrl = character.getSelectionImageUrl();
        }

        return UserResponseDto.builder()
                .nickname(user.getNickname())
                .email(user.getEmail())
                .profileImageUrl(user.getProfileImageUrl())
                .schoolName(user.getCampus().getSchool().getName())
                .campusName(user.getCampus().getName())
                .homeCharacterImageUrl(homeImageUrl)
                .aiCharacterImageUrl(aiImageUrl)
                .aiCharacterName(characterName)
                .userType(user.getUserType())
                .entranceYear(user.getEntranceYear())
                .enrollmentStatus(user.getEnrollmentStatus())
                .grade(user.getGrade())
                .departments(user.getDepartments().stream().map(UserDepartmentResponseDto::from).collect(Collectors.toList()))
                .build();
    }

    @Transactional
    @Override
    public void updateMyInfo(UserUpdateRequestDto dto) {
        User user = getCurrentUser();

        if (dto.nickname() != null && !user.getNickname().equals(dto.nickname())) {
            if (userRepository.existsByNickname(dto.nickname())) {
                throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
            }
        }

        String nextNickname = (dto.nickname() != null) ? dto.nickname() : user.getNickname();
        UserType nextUserType = (dto.userType() != null) ? dto.userType() : user.getUserType();
        Integer nextEntranceYear = (dto.entranceYear() != null) ? dto.entranceYear() : user.getEntranceYear();
        Integer nextGrade = (dto.grade() != null) ? dto.grade() : user.getGrade();
        EnrollmentStatus nextStatus = (dto.enrollmentStatus() != null) ? dto.enrollmentStatus() : user.getEnrollmentStatus();

        validateUpdateInfo(nextUserType, nextEntranceYear, nextGrade, nextStatus);

        Integer finalEntranceYear = (nextUserType == UserType.UNDERGRAD || nextUserType == UserType.GRAD) ? nextEntranceYear : null;
        EnrollmentStatus finalStatus = (nextUserType == UserType.UNDERGRAD || nextUserType == UserType.GRAD) ? nextStatus : null;
        Integer finalGrade = (finalStatus == EnrollmentStatus.ENROLLED || finalStatus == EnrollmentStatus.LEAVE_OF_ABSENCE || finalStatus == EnrollmentStatus.MILITARY_LEAVE) ? nextGrade : null;

        user.update(nextNickname, nextUserType, finalEntranceYear, finalGrade, finalStatus);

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
        
        return convertToDtoWithStatus(posts, user); // 👈 공통 변환 메서드 사용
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
                .map(PostLike::getPost); // PostLike -> Post 변환
        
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
        // findScrappedPostsByUser 메서드 복구로 에러 해결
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
        return petitionRepository.findAllByUserOrderByCreatedAtDesc(user, pageable)
                .map(PetitionResponseDto::fromForList);
    }

    @Override
    public Page<PetitionResponseDto> getMySignedPetitions(Pageable pageable) {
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
}