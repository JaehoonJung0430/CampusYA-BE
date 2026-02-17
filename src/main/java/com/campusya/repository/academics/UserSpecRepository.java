package com.campusya.repository.academics;

import com.campusya.domain.academics.UserSpec;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserSpecRepository extends JpaRepository<UserSpec, Long> {
    List<UserSpec> findAllByUserOrderByDateDesc(User user);
}