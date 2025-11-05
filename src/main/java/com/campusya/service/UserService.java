package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.dto.user.PasswordUpdateRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

public interface UserService {
    UserResponseDto getMyInfo();
    void updateMyInfo(UserUpdateRequestDto dto);
    void deleteMyAccount();

    Page<PostListResponseDto> getMyPosts(Pageable pageable);

    Page<CommentResponseDto> getMyComments(Pageable pageable);

    Page<PostListResponseDto> getMyLikedPosts(Pageable pageable);

    Page<CommentResponseDto> getMyLikedComments(Pageable pageable);

    void updateProfileImage(MultipartFile imageFile) throws IOException;

    void updatePassword(PasswordUpdateRequestDto dto);
}