package com.campusya.service;

import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;

public interface UserService {
    UserResponseDto getMyInfo();
    void updateMyInfo(UserUpdateRequestDto dto);
    void deleteMyAccount();
}