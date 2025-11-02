package com.campusya.repository.user;

import com.campusya.domain.user.UserDepartment;
import com.campusya.domain.user.UserDepartmentId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.campusya.domain.user.User;

@Repository
public interface UserDepartmentRepository extends JpaRepository<UserDepartment, UserDepartmentId> {
    void deleteAllByUser(User user);
}