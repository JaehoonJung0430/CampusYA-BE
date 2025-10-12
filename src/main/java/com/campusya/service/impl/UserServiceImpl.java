package com.campusya.service.impl;

import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;
import com.campusya.repository.user.UserDepartmentRepository;
import com.campusya.domain.enums.AccountStatus;
import com.campusya.util.RedisUtil;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final RedisUtil redisUtil;

    @Override
    public UserResponseDto getMyInfo() {
        // 1. 현재 로그인한 사용자의 이메일(ID) 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. 이메일로 User 엔티티 조회
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 3. 조회된 User 엔티티를 UserResponseDto로 변환하여 반환
        return UserResponseDto.from(user);
    }

    @Transactional
    @Override
    public void updateMyInfo(UserUpdateRequestDto dto) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 닉네임 중복 확인 (요청에 닉네임이 포함된 경우에만)
        if (dto.nickname() != null && !user.getNickname().equals(dto.nickname())) {
            if (userRepository.existsByNickname(dto.nickname())) {
                throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
            }
        }

        // 3. 기본 정보 업데이트 (닉네임, 사용자 타입 등)
        user.update(dto);

        // 4. 학과 정보 업데이트 (요청에 학과 목록이 포함된 경우에만)
        if (dto.departments() != null) {
            // 4-1. [수정] 기존 학과 정보를 모두 삭제
            userDepartmentRepository.deleteAllByUser(user);

            // 4-2. [수정] 새로운 학과 정보를 DB에 직접 저장
            dto.departments().forEach(deptInfo -> {
                Department department = departmentRepository.findById(deptInfo.departmentId())
                        .orElseThrow(() -> new IllegalArgumentException("학과 정보를 찾을 수 없습니다."));
                UserDepartment userDepartment = UserDepartment.builder()
                        .user(user)
                        .department(department)
                        .id(new UserDepartmentId(user.getId(), department.getId(), deptInfo.majorType()))
                        .build();
                userDepartmentRepository.save(userDepartment); // 직접 저장
            });
        }
    }

    @Transactional
    @Override
    public void deleteMyAccount() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // user.withdraw() 메소드를 호출하여 상태 변경
        user.withdraw();

        // 로그아웃 처리: Redis에 저장된 RefreshToken 삭제
        redisUtil.deleteData("RT_" + email); // "RT_"는 AuthServiceImpl의 REFRESH_TOKEN_PREFIX와 동일해야 합니다.
    }
}