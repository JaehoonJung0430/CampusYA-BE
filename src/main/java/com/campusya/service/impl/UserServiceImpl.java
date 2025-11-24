// src/main/java/com/campusya/service/impl/UserServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.enums.EnrollmentStatus; // 👈 [필수] 추가됨
import com.campusya.domain.enums.UserType; // 👈 [필수] 추가됨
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
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.board.post.PostScrapRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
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

import java.io.IOException;
import java.util.Objects; // 👈 [필수] 추가됨
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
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

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public UserResponseDto getMyInfo() {
        User user = getCurrentUser();
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId()).orElse(null);

        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) {
            characterName = character.getName();
            homeImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.HOME)
                    .map(CharacterImage::getImageUrl).orElse(null);
            aiImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.AI)
                    .map(CharacterImage::getImageUrl).orElse(null);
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

        // 1. 닉네임 유일성 검사
        if (dto.nickname() != null && !user.getNickname().equals(dto.nickname())) {
            if (userRepository.existsByNickname(dto.nickname())) {
                throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
            }
        }

        // 2. '최종 데이터' 상태 조합
        String nextNickname = (dto.nickname() != null) ? dto.nickname() : user.getNickname();
        UserType nextUserType = (dto.userType() != null) ? dto.userType() : user.getUserType();
        Integer nextEntranceYear = (dto.entranceYear() != null) ? dto.entranceYear() : user.getEntranceYear();
        Integer nextGrade = (dto.grade() != null) ? dto.grade() : user.getGrade();
        EnrollmentStatus nextStatus = (dto.enrollmentStatus() != null) ? dto.enrollmentStatus() : user.getEnrollmentStatus();

        // 3. '최종 데이터' 유효성 검사
        validateUpdateInfo(nextUserType, nextEntranceYear, nextGrade, nextStatus);

        // 4. 학적 정보가 아닌 값들(e.g., 졸업생->재학생)을 정제
        Integer finalEntranceYear = (nextUserType == UserType.UNDERGRAD || nextUserType == UserType.GRAD) ? nextEntranceYear : null;
        EnrollmentStatus finalStatus = (nextUserType == UserType.UNDERGRAD || nextUserType == UserType.GRAD) ? nextStatus : null;
        Integer finalGrade = (finalStatus == EnrollmentStatus.ENROLLED || finalStatus == EnrollmentStatus.LEAVE_OF_ABSENCE || finalStatus == EnrollmentStatus.MILITARY_LEAVE) ? nextGrade : null;

        // 5. DB 업데이트
        user.update(nextNickname, nextUserType, finalEntranceYear, finalGrade, finalStatus);

        // 6. 학과 정보 업데이트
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

    /**
     * 회원정보 수정 DTO 조건부 유효성 검사 헬퍼 메서드
     */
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
        return postRepository.findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(user, pageable)
                .map(PostListResponseDto::from);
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
        return postLikeRepository.findLikedPostsByUser(user, pageable)
                .map(postLike -> PostListResponseDto.from(postLike.getPost()));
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
        return postScrapRepository.findScrappedPostsByUser(user, pageable)
                .map(PostListResponseDto::from);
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
}