package com.campusya.service.impl;

import com.campusya.domain.board.comment.CommentLike;
import com.campusya.domain.board.post.PostLike;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.user.UserDepartmentResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.dto.user.PasswordUpdateRequestDto;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.UserService;
import com.campusya.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.service.S3UploadService;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Objects;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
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

    // 👇 [추가] getCurrentUser 헬퍼 메소드 (AiServiceImpl에서 가져옴)
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public UserResponseDto getMyInfo() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElse(null);

        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) {
            characterName = character.getName();
            homeImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.HOME)
                    .map(CharacterImage::getImageUrl)
                    .orElse(null);
            aiImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.AI)
                    .map(CharacterImage::getImageUrl)
                    .orElse(null);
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
                .departments(user.getDepartments().stream()
                        .map(UserDepartmentResponseDto::from)
                        .collect(Collectors.toList()))
                .build();
    }

    @Transactional
    @Override
    public void updateMyInfo(UserUpdateRequestDto dto) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        if (dto.nickname() != null && !user.getNickname().equals(dto.nickname())) {
            if (userRepository.existsByNickname(dto.nickname())) {
                throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
            }
        }
        user.update(dto);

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

    @Transactional
    @Override
    public void deleteMyAccount() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        user.withdraw();
        redisUtil.deleteData("RT_" + email);
    }

    // 👇 [수정] 내가 쓴 글 조회 로직 구현
    @Override
    public Page<PostListResponseDto> getMyPosts(Pageable pageable) {
        User user = getCurrentUser(); // 현재 사용자 조회
        
        return postRepository.findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(user, pageable)
                .map(PostListResponseDto::from); // DTO로 변환
    }

    // 👇 [수정] 내가 쓴 댓글 조회 로직 구현
    @Override
    public Page<CommentResponseDto> getMyComments(Pageable pageable) {
        User user = getCurrentUser(); // 현재 사용자 조회

        return commentRepository.findAllByUserAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(user, pageable)
                .map(CommentResponseDto::from); // DTO로 변환 (새로 추가한 from 메소드 사용)
    }

    // 👇 [수정] 내가 좋아요 한 글 조회 로직 구현
    @Override
    public Page<PostListResponseDto> getMyLikedPosts(Pageable pageable) {
        User user = getCurrentUser(); // 현재 사용자 조회
        
        // 1. PostLike 목록을 페이지네이션하여 조회
        Page<PostLike> likedPostsPage = postLikeRepository.findLikedPostsByUser(user, pageable);
        
        // 2. PostLike 목록에서 Post를 꺼내어 DTO로 변환
        return likedPostsPage.map(postLike -> PostListResponseDto.from(postLike.getPost()));
    }

    // 👇 [수정] 내가 좋아요 한 댓글 조회 로직 구현
    @Override
    public Page<CommentResponseDto> getMyLikedComments(Pageable pageable) {
        User user = getCurrentUser(); // 현재 사용자 조회

        // 1. CommentLike 목록을 페이지네이션하여 조회
        Page<CommentLike> likedCommentsPage = commentLikeRepository.findLikedCommentsByUser(user, pageable);
        
        // 2. CommentLike 목록에서 Comment를 꺼내어 DTO로 변환
        return likedCommentsPage.map(commentLike -> CommentResponseDto.from(commentLike.getComment()));
    }

    @Transactional
    @Override
    public void updateProfileImage(MultipartFile imageFile) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("이미지 파일이 비어있습니다.");
        }

        User user = getCurrentUser();
        String oldImageUrl = user.getProfileImageUrl(); // 👈 1. 기존 이미지 URL 백업

        // 2. 새 이미지 S3에 업로드
        String newImageUrl = s3UploadService.uploadFile(imageFile, "profile");

        // 3. DB에 새 이미지 URL 반영
        user.updateProfileImage(newImageUrl);
        
        // 4. 기존 이미지가 기본 이미지가 아닐 경우에만 S3에서 삭제
        if (oldImageUrl != null && !oldImageUrl.equals(User.DEFAULT_PROFILE_IMAGE_URL)) {
            s3UploadService.deleteFile(oldImageUrl);
        }
    }

    @Transactional
    @Override
    public void updatePassword(PasswordUpdateRequestDto dto) {
        // 1. 현재 사용자 조회
        User user = getCurrentUser();

        // 2. 현재 비밀번호가 일치하는지 확인
        if (!passwordEncoder.matches(dto.currentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("현재 비밀번호가 일치하지 않습니다.");
        }

        // 3. 새 비밀번호를 암호화하여 저장
        // (DTO의 @Pattern 유효성 검사는 Controller 단계에서 이미 완료됨)
        user.updatePassword(passwordEncoder.encode(dto.newPassword()));
    }
}