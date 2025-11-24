package com.campusya.repository.user;

import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List; // 👈 List 임포트

@Repository
public interface UserDepartmentRepository extends JpaRepository<UserDepartment, UserDepartmentId> {
    
    void deleteAllByUser(User user);

    // 👇 [추가] 유저의 모든 학과 정보 조회 (Auto-Pin 로직용)
    List<UserDepartment> findAllByUser(User user);
}